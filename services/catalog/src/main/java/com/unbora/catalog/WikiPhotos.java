package com.unbora.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jsoup.Jsoup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Foto de museus, parques, teatros e pontos conhecidos, com autor e licenca, da Wikimedia Commons.
 * O mapa aberto liga o lugar ao item do Wikidata, entao a foto e mesmo daquele lugar. Sem chave e sem custo.
 */
@Service
class WikiPhotos {

    /** Bares e restaurantes so usam foto do proprio site. */
    static final List<String> OWN_SITE_ONLY = List.of(
            "restaurant", "fast_food_restaurant", "cafe", "ice_cream_shop", "bar", "night_club");

    private static final Logger log = LoggerFactory.getLogger(WikiPhotos.class);
    // as duas APIs aceitam ate 50 itens por pedido
    private static final int BATCH = 50;
    private static final Set<String> FORMATS = Set.of("image/jpeg", "image/png", "image/webp");

    private final PlaceRepository repository;
    private final ObjectMapper objectMapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    WikiPhotos(PlaceRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
    }

    @Scheduled(initialDelayString = "PT1M", fixedDelayString = "PT1M")
    void findPhotos() throws InterruptedException {
        List<String> items = repository.wikidataToCheck(OWN_SITE_ONLY, BATCH);
        if (items.isEmpty()) return;
        try {
            Map<String, Photo> found = photosOf(items);
            found.forEach((item, photo) -> repository.saveWikiPhoto(item, photo, OWN_SITE_ONLY));
            repository.markWikidataChecked(items);
            log.info("Wikimedia: {} fotos para {} lugares", found.size(), items.size());
        } catch (IOException e) {
            log.warn("Wikimedia indisponivel: {}", e.getMessage());
        }
    }

    Map<String, Photo> photosOf(List<String> items) throws IOException, InterruptedException {
        Map<String, String> files = files(get("https://www.wikidata.org/w/api.php?action=wbgetentities&format=json&props=claims&ids="
                + encode(String.join("|", items))));
        if (files.isEmpty()) return Map.of();
        String titles = files.values().stream().distinct().map(file -> "File:" + file).collect(Collectors.joining("|"));
        JsonNode info = get("https://commons.wikimedia.org/w/api.php?action=query&format=json&prop=imageinfo"
                + "&iiprop=url%7Csize%7Cmime%7Cextmetadata&iiurlwidth=1280&titles=" + encode(titles));
        Map<String, Photo> byFile = photos(info);
        Map<String, Photo> found = new LinkedHashMap<>();
        files.forEach((item, file) -> {
            Photo photo = byFile.get(file);
            if (photo != null) found.put(item, photo);
        });
        return found;
    }

    /** Arquivo da imagem principal (P18) de cada item. */
    static Map<String, String> files(JsonNode body) throws IOException {
        if (body.has("error")) throw new IOException("Wikidata: " + body.path("error").path("code").asText());
        Map<String, String> files = new LinkedHashMap<>();
        body.path("entities").fields().forEachRemaining(entity -> {
            JsonNode images = entity.getValue().path("claims").path("P18");
            JsonNode chosen = images.path(0);
            for (JsonNode image : images) {
                if ("preferred".equals(image.path("rank").asText())) {
                    chosen = image;
                    break;
                }
            }
            String file = chosen.path("mainsnak").path("datavalue").path("value").asText("").replace('_', ' ').trim();
            // um item redirecionado volta com o codigo novo; o lugar guarda o antigo
            String item = entity.getValue().path("redirects").path("from").asText(entity.getKey());
            if (!file.isEmpty()) files.put(item, file);
        });
        return files;
    }

    /** So entra foto com autor ou licenca para citar, e num formato que cabe na tela. */
    static Map<String, Photo> photos(JsonNode body) throws IOException {
        if (body.has("error")) throw new IOException("Commons: " + body.path("error").path("code").asText());
        Map<String, Photo> photos = new HashMap<>();
        for (JsonNode page : body.path("query").path("pages")) {
            String file = page.path("title").asText("").replaceFirst("^[^:]+:", "");
            photo(page.path("imageinfo").path(0)).ifPresent(photo -> photos.put(file, photo));
        }
        return photos;
    }

    private static Optional<Photo> photo(JsonNode info) {
        int width = info.path("width").asInt();
        int height = info.path("height").asInt();
        String url = info.path("thumburl").asText("");
        if (!FORMATS.contains(info.path("mime").asText()) || !url.startsWith("https://") || width < 640 || height < 400) return Optional.empty();
        double shape = (double) width / height;
        if (shape < 0.6 || shape > 2.6) return Optional.empty();
        String author = Jsoup.parse(info.path("extmetadata").path("Artist").path("value").asText("")).text().trim();
        if (author.length() > 80) author = author.substring(0, 80).trim();
        String license = info.path("extmetadata").path("LicenseShortName").path("value").asText("").trim();
        if (license.isEmpty()) return Optional.empty();
        String credit = (author.isEmpty() ? "" : author + ", ") + license + ", Wikimedia Commons";
        return Optional.of(new Photo(url, credit, info.path("descriptionurl").asText("https://commons.wikimedia.org")));
    }

    private JsonNode get(String url) throws IOException, InterruptedException {
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20))
                .header("User-Agent", "UnboraBot/1.0 (https://unbora.com.br)").build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IOException("HTTP " + response.statusCode());
        return objectMapper.readTree(response.body());
    }

    private static String encode(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }
}
