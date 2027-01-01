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
import java.util.LinkedHashMap;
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
    /** Subir quando a consulta mudar: as regioes antigas sao refeitas sozinhas. */
    private static final int IMPORT_VERSION = 2;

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

    /** Alguem espera uma regiao, ou uma falhou ha pouco. */
    boolean isBusy() {
        long now = System.currentTimeMillis();
        return pendingOrFailed.values().stream().anyMatch(retryAt -> retryAt >= now);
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

    /** Refaz, uma por vez, as regioes trazidas por uma versao antiga da consulta. As fotos ja achadas ficam. */
    @Scheduled(initialDelayString = "PT2M", fixedDelayString = "PT2M")
    void refreshOldRegion() {
        repository.outdatedRegion(IMPORT_VERSION).ifPresent(old -> importInBackground(Region.ofCell(old.cell()), old.city()));
    }

    int importRegion(Region region, String city) throws IOException, InterruptedException {
        List<Place> places = fetch(region, city);
        repository.upsert(places);
        repository.markImported(region.cell(), places.size(), IMPORT_VERSION);
        return places.size();
    }

    private List<Place> fetch(Region region, String city) throws IOException, InterruptedException {
        // um lugar pode vir em mais de um grupo
        Map<String, Place> unique = new LinkedHashMap<>();
        for (Place place : OsmMapper.map(overpass(query(region.cellCenter())), city)) unique.putIfAbsent(place.id(), place);
        return List.copyOf(unique.values());
    }

    /**
     * Cada grupo tem o seu limite. Com um limite so, os bares e restaurantes de uma cidade grande
     * ocupavam tudo, e os parques e museus ficavam de fora. Comida perto do centro e com horario vem antes.
     */
    static String query(Region center) {
        String far = around(Region.IMPORT_RADIUS_KM, center);
        String food = "[\"amenity\"~\"^(restaurant|cafe|bar|pub|fast_food|ice_cream|nightclub)$\"][\"name\"]";
        return """
                [out:json][timeout:120];
                (
                  nwr%1$s["tourism"~"^(attraction|museum|viewpoint|gallery)$"]["name"];
                  nwr%1$s["leisure"~"^(park|beach_resort)$"]["name"];
                  nwr%1$s["amenity"~"^(cinema|theatre|arts_centre)$"]["name"];
                );
                out center tags 8000;
                nwr%2$s%3$s["opening_hours"];
                out center tags 6000;
                nwr%1$s%3$s["opening_hours"];
                out center tags 4000;
                nwr%1$s%3$s[!"opening_hours"];
                out center tags 3000;
                """.formatted(far, around(6, center), food);
    }

    private static String around(double km, Region center) {
        return String.format(Locale.ROOT, "(around:%d,%.4f,%.4f)", (int) (km * 1000), center.lat(), center.lng());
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
