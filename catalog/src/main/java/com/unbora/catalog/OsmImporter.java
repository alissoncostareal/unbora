package com.unbora.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Importa do OpenStreetMap, em segundo plano, a regiao em que alguem buscou. */
@Service
class OsmImporter {

    private static final Logger log = LoggerFactory.getLogger(OsmImporter.class);
    private static final Duration RETRY_AFTER = Duration.ofMinutes(1);
    private static final int MAX_QUEUE = 20;

    private final List<String> overpassUrls;
    private final String geocoderUrl;
    private final PlaceRepository repository;
    private final ObjectMapper objectMapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    // uma importacao por vez: os servidores publicos do OpenStreetMap limitam o uso
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Map<String, Long> pendingOrFailed = new ConcurrentHashMap<>();
    private final Map<String, Optional<Region>> geocoded = new ConcurrentHashMap<>();

    OsmImporter(@Value("${catalog.overpass-url}") String overpassUrl,
                @Value("${catalog.geocoder-url}") String geocoderUrl,
                PlaceRepository repository, ObjectMapper objectMapper) {
        this.overpassUrls = List.of(overpassUrl.split("\\s*,\\s*"));
        this.geocoderUrl = geocoderUrl;
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    void importInBackground(Region region, String city) {
        String cell = region.cell();
        long now = System.currentTimeMillis();
        pendingOrFailed.values().removeIf(retryAt -> retryAt < now);
        if (pendingOrFailed.size() >= MAX_QUEUE) return;
        if (pendingOrFailed.putIfAbsent(cell, Long.MAX_VALUE) != null) return;
        worker.submit(() -> {
            try {
                log.info("Regiao {} importada: {} lugares", cell, importRegion(region, city));
                pendingOrFailed.remove(cell);
            } catch (Exception e) {
                log.warn("Importacao da regiao {} falhou: {}", cell, e.getMessage());
                pendingOrFailed.put(cell, System.currentTimeMillis() + RETRY_AFTER.toMillis());
            }
        });
    }

    /** Regioes importadas antes de o catalogo guardar o Wikidata: busca so o que falta, uma por vez. */
    @Scheduled(initialDelayString = "PT2M", fixedDelayString = "PT5M")
    void completeOldRegion() {
        repository.regionWithoutWikidata().ifPresent(cell -> {
            if (pendingOrFailed.putIfAbsent(cell, Long.MAX_VALUE) != null) return;
            worker.submit(() -> {
                try {
                    String[] point = cell.split(",");
                    List<Place> places = fetch(new Region(Double.parseDouble(point[0]), Double.parseDouble(point[1])), "");
                    repository.completeTags(cell, places);
                    log.info("Regiao {} completada: {} lugares", cell, places.size());
                } catch (Exception e) {
                    log.warn("Regiao {} continua incompleta: {}", cell, e.getMessage());
                } finally {
                    pendingOrFailed.remove(cell);
                }
            });
        });
    }

    int importRegion(Region region, String city) throws IOException, InterruptedException {
        List<Place> places = fetch(region, city);
        repository.upsert(places);
        repository.markImported(region.cell(), places.size());
        return places.size();
    }

    private List<Place> fetch(Region region, String city) throws IOException, InterruptedException {
        Region center = region.cellCenter();
        String around = String.format(Locale.ROOT, "(around:%d,%.4f,%.4f)",
                (int) (Region.IMPORT_RADIUS_KM * 1000), center.lat(), center.lng());
        String query = """
                [out:json][timeout:120];
                (
                  nwr%1$s["amenity"~"^(restaurant|cafe|bar|pub|fast_food|ice_cream|nightclub|cinema|theatre|arts_centre)$"]["name"];
                  nwr%1$s["leisure"~"^(park|beach_resort)$"]["name"];
                  nwr%1$s["tourism"~"^(attraction|museum|viewpoint|gallery)$"]["name"];
                );
                out center tags 8000;
                """.formatted(around);
        JsonNode root = overpass(query);
        return OsmMapper.map(root, city);
    }

    /** Os servidores publicos recusam pedidos quando estao cheios: tenta cada um, na ordem. */
    private JsonNode overpass(String query) throws IOException, InterruptedException {
        IOException last = null;
        for (String url : overpassUrls) {
            try {
                JsonNode root = objectMapper.readTree(send(HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(150))
                        .header("Content-Type", "application/x-www-form-urlencoded")
                        .header("User-Agent", "unbora-catalog/1.0")
                        .POST(HttpRequest.BodyPublishers.ofString("data=" + URLEncoder.encode(query, StandardCharsets.UTF_8)))
                        .build()));
                // o Overpass responde 200 com "remark" quando estoura tempo ou memoria
                if (root.path("elements").isEmpty() && root.has("remark")) throw new IOException(root.path("remark").asText());
                return root;
            } catch (IOException e) {
                log.warn("{} nao respondeu a importacao: {}", URI.create(url).getHost(), e.getMessage());
                last = e;
            }
        }
        throw last;
    }

    /** Coordenada de uma cidade, quando quem busca nao manda a sua. */
    Optional<Region> locate(String city, String country) {
        String text = country == null || country.isBlank() ? city : city + ", " + country;
        Optional<Region> known = geocoded.get(text.toLowerCase(Locale.ROOT));
        if (known != null) return known;
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(geocoderUrl
                            + "?format=json&limit=1&q=" + URLEncoder.encode(text, StandardCharsets.UTF_8)))
                    .timeout(Duration.ofSeconds(2))
                    .header("User-Agent", "unbora-catalog/1.0")
                    .build();
            JsonNode first = objectMapper.readTree(send(request)).path(0);
            Optional<Region> found = first.has("lat")
                    ? Optional.of(new Region(first.path("lat").asDouble(), first.path("lon").asDouble()))
                    : Optional.empty();
            if (geocoded.size() < 5000) geocoded.put(text.toLowerCase(Locale.ROOT), found);
            return found;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (Exception e) {
            log.warn("Nao achei a coordenada de {}: {}", text, e.getMessage());
            return Optional.empty();
        }
    }

    private String send(HttpRequest request) throws IOException, InterruptedException {
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode());
        return response.body();
    }
}
