package com.unbora.api.domain.location;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.text.Normalizer;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Foto da cidade, com credito ao autor. Primeiro o Pexels (fotos mais bonitas, gratis),
 * aceitando so foto cuja descricao cita a cidade; depois a foto principal do artigo
 * da cidade na Wikipedia, em portugues e depois em ingles. Busca uma vez por cidade e guarda: as duas limitam pedidos.
 */
@Service
public class CityPhotoService {

    public record CityPhoto(String image, String credit, String page) {
    }

    private static final Logger log = LoggerFactory.getLogger(CityPhotoService.class);
    private static final String AGENT = "UnboraBot/1.0 (https://unbora.com.br)";
    private static final Pattern CITY_WORDS = Pattern.compile(
            "munic[ií]pio|cidade|capital|city|town|comuna|vila|metr[oó]pole", Pattern.CASE_INSENSITIVE);
    private static final Pattern NOT_PHOTO = Pattern.compile("\\.(svg|png|gif)$", Pattern.CASE_INSENSITIVE);

    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, Optional<CityPhoto>> cache = new ConcurrentHashMap<>();
    private final String pexelsKey;

    public CityPhotoService(@Value("${unbora.pexels.api-key:}") String pexelsKey) {
        this.pexelsKey = pexelsKey == null ? "" : pexelsKey.trim();
    }

    public Optional<CityPhoto> photo(String city, String region, Double lat, Double lng) {
        return photo(city, region, null, lat, lng);
    }

    public Optional<CityPhoto> photo(String city, String region, String country, Double lat, Double lng) {
        String name = city == null ? "" : city.trim();
        if (name.isEmpty() || name.length() > 120) return Optional.empty();
        String key = (name + "|" + (region == null ? "" : region.trim())).toLowerCase(Locale.ROOT);
        Optional<CityPhoto> known = cache.get(key);
        if (known != null) return known;
        try {
            Optional<CityPhoto> found = pexels(name, country);
            if (found.isEmpty()) found = lookup(name, region, lat, lng);
            if (cache.size() > 5000) cache.clear();
            cache.put(key, found);
            return found;
        } catch (Exception e) {
            // falha de rede nao fica guardada: tenta de novo na proxima visita
            log.warn("Foto da cidade indisponivel: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private Optional<CityPhoto> pexels(String city, String country) {
        if (pexelsKey.isEmpty()) return Optional.empty();
        try {
            String query = country == null || country.isBlank() ? city : city + " " + country.trim();
            String url = "https://api.pexels.com/v1/search?orientation=landscape&size=large&per_page=30&query="
                    + URLEncoder.encode(query, StandardCharsets.UTF_8);
            HttpResponse<String> response = httpClient.send(HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(6)).header("Authorization", pexelsKey).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("Pexels respondeu HTTP {}", response.statusCode());
                return Optional.empty();
            }
            return choosePexels(objectMapper.readTree(response.body()), city);
        } catch (Exception e) {
            log.warn("Pexels indisponivel: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /** So aceita foto cuja descricao cita a cidade: "Fortaleza" nao pode virar um forte em Portugal. */
    static Optional<CityPhoto> choosePexels(JsonNode body, String city) {
        String wanted = plain(city);
        for (JsonNode photo : body.path("photos")) {
            String alt = plain(photo.path("alt").asText("") + " " + photo.path("url").asText("").replace('-', ' '));
            if (!(" " + alt + " ").contains(" " + wanted + " ")) continue;
            if (photo.path("width").asInt() < 1600 || photo.path("height").asInt() >= photo.path("width").asInt()) continue;
            String image = photo.path("src").path("large2x").asText("");
            if (image.isEmpty()) continue;
            String author = photo.path("photographer").asText("").trim();
            String credit = author.isEmpty() ? "Pexels" : author + ", Pexels";
            return Optional.of(new CityPhoto(image, credit, photo.path("url").asText("https://www.pexels.com")));
        }
        return Optional.empty();
    }

    private static String plain(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
    }

    /** O artigo em portugues pode nao ter coordenada nem descricao; o ingles costuma ter. */
    private Optional<CityPhoto> lookup(String city, String region, Double lat, Double lng) throws Exception {
        Exception failure = null;
        for (String lang : List.of("pt", "en")) {
            try {
                Optional<CityPhoto> found = lookup(lang, city, region, lat, lng);
                if (found.isPresent()) return found;
            } catch (IOException | IllegalStateException e) {
                failure = e;
            }
        }
        if (failure != null) throw failure;
        return Optional.empty();
    }

    private Optional<CityPhoto> lookup(String lang, String city, String region, Double lat, Double lng) throws Exception {
        List<String> titles = new ArrayList<>();
        if (region != null && !region.isBlank() && !region.trim().equalsIgnoreCase(city)) {
            titles.add(city + " (" + region.trim() + ")");
        }
        titles.add(city);
        JsonNode pages = get(lang, Map.of(
                "action", "query", "format", "json", "redirects", "1",
                "titles", String.join("|", titles),
                "prop", "pageimages|pageprops|description|coordinates",
                "piprop", "name", "ppprop", "disambiguation|wikibase_item")).path("query").path("pages");
        if (lat != null && lng != null) fillCoordinates(pages);
        Optional<String> file = chooseImage(pages, titles, lat, lng);
        if (file.isEmpty()) return Optional.empty();

        JsonNode info = get(lang, Map.of(
                "action", "query", "format", "json",
                "titles", "File:" + file.get(),
                "prop", "imageinfo", "iiprop", "url|size|extmetadata", "iiurlwidth", "2000"))
                .path("query").path("pages");
        return photoFrom(info, file.get());
    }

    /** Artigo sem coordenada (como o de Punta del Este em portugues) usa a do Wikidata. */
    private void fillCoordinates(JsonNode pages) throws Exception {
        Map<String, ObjectNode> waiting = new HashMap<>();
        for (JsonNode page : pages) {
            String item = page.path("pageprops").path("wikibase_item").asText("");
            if (!item.isEmpty() && page.path("coordinates").isMissingNode()) waiting.put(item, (ObjectNode) page);
        }
        if (waiting.isEmpty()) return;
        JsonNode entities = get("wikidata", Map.of("action", "wbgetentities", "format", "json",
                "ids", String.join("|", waiting.keySet()), "props", "claims")).path("entities");
        waiting.forEach((item, page) -> {
            JsonNode spot = entities.path(item).path("claims").path("P625").path(0)
                    .path("mainsnak").path("datavalue").path("value");
            if (!spot.has("latitude")) return;
            page.putArray("coordinates").addObject()
                    .put("lat", spot.path("latitude").asDouble()).put("lon", spot.path("longitude").asDouble());
        });
    }

    /** Escolhe o artigo da cidade e devolve o nome do arquivo da foto principal. */
    static Optional<String> chooseImage(JsonNode pages, List<String> titles, Double lat, Double lng) {
        JsonNode best = null;
        int bestOrder = Integer.MAX_VALUE;
        for (JsonNode page : pages) {
            if (page.has("missing") || page.path("pageprops").has("disambiguation")) continue;
            String image = page.path("pageimage").asText("");
            if (image.isEmpty() || NOT_PHOTO.matcher(image).find()) continue;
            JsonNode spot = page.path("coordinates").path(0);
            boolean fits;
            if (!spot.isMissingNode() && lat != null && lng != null) {
                fits = km(spot.path("lat").asDouble(), spot.path("lon").asDouble(), lat, lng) < 60;
            } else {
                fits = CITY_WORDS.matcher(page.path("description").asText("")).find();
            }
            if (!fits) continue;
            int order = indexOf(titles, page.path("title").asText(""));
            if (best == null || order < bestOrder) {
                best = page;
                bestOrder = order;
            }
        }
        return best == null ? Optional.empty() : Optional.of(best.path("pageimage").asText());
    }

    static Optional<CityPhoto> photoFrom(JsonNode pages, String file) {
        for (JsonNode page : pages) {
            JsonNode info = page.path("imageinfo").path(0);
            String url = info.path("thumburl").asText("");
            if (url.isEmpty() || info.path("width").asInt() < 1000 || info.path("height").asInt() > info.path("width").asInt()) {
                return Optional.empty();
            }
            JsonNode meta = info.path("extmetadata");
            String author = meta.path("Artist").path("value").asText("")
                    .replaceAll("<[^>]+>", "").replace("&amp;", "&").replaceAll("\\s+", " ").trim();
            if (author.length() > 80) author = author.substring(0, 80).trim();
            String license = meta.path("LicenseShortName").path("value").asText("");
            String credit = author.isEmpty() ? license : license.isEmpty() ? author : author + ", " + license;
            String pageUrl = info.path("descriptionurl").asText("https://commons.wikimedia.org/wiki/File:" + file);
            return Optional.of(new CityPhoto(url, credit, pageUrl));
        }
        return Optional.empty();
    }

    private static int indexOf(List<String> titles, String title) {
        for (int i = 0; i < titles.size(); i++) if (titles.get(i).equalsIgnoreCase(title)) return i;
        return titles.size();
    }

    private static double km(double aLat, double aLng, double bLat, double bLng) {
        double rad = Math.PI / 180;
        double x = (bLng - aLng) * rad * Math.cos((aLat + bLat) / 2 * rad);
        return Math.hypot(x, (bLat - aLat) * rad) * 6371;
    }

    private JsonNode get(String site, Map<String, String> params) throws Exception {
        JsonNode body = request(site, params);
        if (body.has("error")) throw new IllegalStateException("Wikipedia: " + body.path("error").path("code").asText());
        return body;
    }

    JsonNode request(String site, Map<String, String> params) throws Exception {
        String host = site.equals("wikidata") ? "www.wikidata.org" : site + ".wikipedia.org";
        StringBuilder url = new StringBuilder("https://").append(host).append("/w/api.php?");
        params.forEach((k, v) -> url.append(k).append('=').append(URLEncoder.encode(v, StandardCharsets.UTF_8)).append('&'));
        HttpResponse<String> response = httpClient.send(HttpRequest.newBuilder(URI.create(url.toString()))
                .timeout(Duration.ofSeconds(6)).header("User-Agent", AGENT).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IllegalStateException("Wikipedia HTTP " + response.statusCode());
        return objectMapper.readTree(response.body());
    }
}
