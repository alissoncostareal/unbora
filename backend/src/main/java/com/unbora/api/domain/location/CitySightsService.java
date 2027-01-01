package com.unbora.api.domain.location;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Pontos conhecidos perto da cidade (pracas, praias, museus, teatros...) com a foto real
 * do artigo na Wikipedia e o credito do autor. Gratis e mundial: busca por coordenada,
 * primeiro na Wikipedia em portugues, depois em ingles. Guarda por regiao.
 */
@Service
public class CitySightsService {

    public record Sight(String name, String description, String image, String credit, String page, double km) {
    }

    private static final Logger log = LoggerFactory.getLogger(CitySightsService.class);
    private static final String AGENT = "UnboraBot/1.0 (https://unbora.com.br)";
    private static final int ATTEMPTS = 3;
    /** So o que e passeio: o resto (hospital, ministerio, banco) nao convida ninguem a sair. */
    private static final Pattern LEISURE = Pattern.compile(
            "\\b(praca|parque|praia|museu|teatro|theatro|mercado|jardim|miradouro|mirante|catedral|igreja|basilica|"
                    + "forte|fortaleza de|palacio|centro cultural|centro dragao|ponte|farol|orla|lagoa|feira|santuario|"
                    + "templo|mesquita|castelo|torre|monumento|aquario|zoologico|galeria|plaza|park|beach|museum|theatre|"
                    + "theater|market|garden|gardens|cathedral|church|temple|shrine|mosque|palace|castle|bridge|square|"
                    + "tower|lookout|viewpoint|monument|memorial|fort|pier|zoo|aquarium|opera|gallery|lighthouse|lake)\\b");
    private static final Pattern NOT_LEISURE = Pattern.compile(
            "\\b(hospital|ministerio|ministry|banco|bank|faculdade|universidade|university|escola|school|colegio|college|"
                    + "agency|agencia|assembly|assembleia|tribunal|court|headquarters|sede|office|prisao|prison|cemiterio|cemetery)\\b");

    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final Map<String, List<Sight>> cache = new ConcurrentHashMap<>();

    public List<Sight> sights(double lat, double lng) {
        if (Double.isNaN(lat) || Double.isNaN(lng) || Math.abs(lat) > 90 || Math.abs(lng) > 180) return List.of();
        String key = String.format(Locale.ROOT, "%.2f|%.2f", lat, lng);
        List<Sight> known = cache.get(key);
        if (known != null) return known;
        try {
            Map<String, Candidate> found = new LinkedHashMap<>();
            boolean complete = true;
            for (String lang : List.of("pt", "en")) {
                if (found.size() >= 6) break;
                try {
                    for (Candidate candidate : choose(geosearch(lang, lat, lng), lat, lng)) {
                        found.putIfAbsent(candidate.file, candidate.withLang(lang));
                    }
                } catch (IOException | IllegalStateException e) {
                    // um idioma fora do ar nao derruba o outro
                    complete = false;
                    log.warn("Pontos da cidade indisponiveis em {}: {}", lang, e.getMessage());
                }
            }
            List<Sight> result = credited(new ArrayList<>(found.values()).subList(0, Math.min(8, found.size())));
            if (cache.size() > 5000) cache.clear();
            // resultado curto pode ser uma resposta ruim da Wikipedia: nao guarda, tenta de novo depois
            if (complete && result.size() >= 3) cache.put(key, result);
            return result;
        } catch (Exception e) {
            // falha de rede nao fica guardada: tenta de novo na proxima visita
            log.warn("Pontos da cidade indisponiveis: {}", e.getMessage());
            return List.of();
        }
    }

    record Candidate(String name, String description, String file, double km, String lang) {
        Candidate withLang(String value) {
            return new Candidate(name, description, file, km, value);
        }
    }

    /** Fica com o que e passeio, tem foto de verdade (jpg deitado) e coordenada. */
    static List<Candidate> choose(JsonNode pages, double lat, double lng) {
        List<Candidate> out = new ArrayList<>();
        for (JsonNode page : pages) {
            String title = page.path("title").asText("");
            String description = page.path("description").asText("");
            String file = page.path("pageimage").asText("");
            JsonNode thumb = page.path("thumbnail");
            JsonNode point = page.path("coordinates").path(0);
            String words = plain(title + " " + description);
            if (!LEISURE.matcher(words).find() || NOT_LEISURE.matcher(words).find()) continue;
            if (!file.toLowerCase(Locale.ROOT).matches(".*\\.(jpe?g)$")) continue;
            int width = thumb.path("width").asInt();
            int height = thumb.path("height").asInt();
            if (width < 900 || width < height * 1.15) continue;
            double km = point.isMissingNode() ? 0 : km(lat, lng, point.path("lat").asDouble(), point.path("lon").asDouble());
            out.add(new Candidate(title, description, file, Math.round(km * 10) / 10.0, ""));
        }
        out.sort((a, b) -> Double.compare(a.km, b.km));
        return out;
    }

    private JsonNode geosearch(String lang, double lat, double lng) throws Exception {
        return get(lang, Map.of(
                "action", "query", "generator", "geosearch",
                "ggscoord", lat + "|" + lng, "ggsradius", "10000", "ggslimit", "50",
                "prop", "pageimages|description|coordinates", "piprop", "thumbnail|name",
                "pithumbsize", "1600", "pilicense", "free", "colimit", "50")).path("query").path("pages");
    }

    /** Busca autor e licenca de cada foto; sem credito a foto nao entra. */
    private List<Sight> credited(List<Candidate> candidates) throws Exception {
        if (candidates.isEmpty()) return List.of();
        StringBuilder titles = new StringBuilder();
        for (Candidate candidate : candidates) titles.append(titles.isEmpty() ? "" : "|").append("File:").append(candidate.file);
        JsonNode pages = get("commons", Map.of(
                "action", "query", "titles", titles.toString(), "prop", "imageinfo",
                "iiprop", "url|extmetadata", "iiurlwidth", "1600"));
        Map<String, JsonNode> byFile = new LinkedHashMap<>();
        for (JsonNode page : pages.path("query").path("pages")) {
            byFile.put(norm(page.path("title").asText("").replaceFirst("^[^:]+:", "")), page.path("imageinfo").path(0));
        }
        List<Sight> out = new ArrayList<>();
        for (Candidate candidate : candidates) {
            JsonNode info = byFile.get(norm(candidate.file));
            if (info == null || info.path("thumburl").asText("").isEmpty()) continue;
            out.add(new Sight(candidate.name, candidate.description, info.path("thumburl").asText(),
                    credit(info.path("extmetadata")),
                    "https://" + candidate.lang + ".wikipedia.org/wiki/" + URLEncoder.encode(candidate.name.replace(' ', '_'), StandardCharsets.UTF_8),
                    candidate.km));
        }
        return out;
    }

    static String credit(JsonNode meta) {
        String author = meta.path("Artist").path("value").asText("")
                .replaceAll("<[^>]+>", "").replace("&amp;", "&").replaceAll("\\s+", " ").trim();
        if (author.length() > 60) author = author.substring(0, 60).trim();
        String license = meta.path("LicenseShortName").path("value").asText("");
        return author.isEmpty() ? license : license.isEmpty() ? author : author + ", " + license;
    }

    private static String norm(String file) {
        return file.replace('_', ' ').trim().toLowerCase(Locale.ROOT);
    }

    private static String plain(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private static double km(double aLat, double aLng, double bLat, double bLng) {
        double rad = Math.PI / 180;
        double x = (bLng - aLng) * rad * Math.cos((aLat + bLat) / 2 * rad);
        return Math.hypot(x, (bLat - aLat) * rad) * 6371;
    }

    /** A busca da Wikipedia as vezes responde "ocupado" e volta ao normal em seguida. */
    private JsonNode get(String site, Map<String, String> params) throws Exception {
        for (int attempt = 1; ; attempt++) {
            JsonNode body = request(site, params);
            if (!body.has("error")) return body;
            String code = body.path("error").path("code").asText();
            if (attempt == ATTEMPTS || !code.contains("too-busy")) throw new IllegalStateException("Wikipedia: " + code);
            Thread.sleep(500L * attempt);
        }
    }

    JsonNode request(String site, Map<String, String> params) throws Exception {
        String host = site.equals("commons") ? "commons.wikimedia.org" : site + ".wikipedia.org";
        StringBuilder url = new StringBuilder("https://").append(host).append("/w/api.php?format=json&");
        params.forEach((k, v) -> url.append(k).append('=').append(URLEncoder.encode(v, StandardCharsets.UTF_8)).append('&'));
        HttpResponse<String> response = httpClient.send(HttpRequest.newBuilder(URI.create(url.toString()))
                .timeout(Duration.ofSeconds(8)).header("User-Agent", AGENT).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IllegalStateException("Wikimedia HTTP " + response.statusCode());
        return objectMapper.readTree(response.body());
    }
}
