package com.unbora.api.domain.location;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Cidades do mundo pelo Photon (dados do OpenStreetMap), sem chave e sem cobranca.
 * O servidor publico tem uso justo: se o volume crescer, hospede o seu (PHOTON_URL).
 */
@Service
public class CityLookupService {

    private static final Logger log = LoggerFactory.getLogger(CityLookupService.class);

    private final String baseUrl;
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public CityLookupService(@Value("${unbora.photon.url:https://photon.komoot.io}") String baseUrl) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    public List<CitySuggestion> suggest(String query) {
        String input = query == null ? "" : query.trim();
        if (input.length() < 2) return List.of();
        if (input.length() > 80) input = input.substring(0, 80);
        return fetch("/api/?layer=city&limit=12&q=" + URLEncoder.encode(input, StandardCharsets.UTF_8))
                .stream().limit(6).toList();
    }

    public CitySuggestion here(double latitude, double longitude) {
        return fetch("/reverse?layer=city&lat=" + latitude + "&lon=" + longitude)
                .stream().findFirst().orElse(null);
    }

    private List<CitySuggestion> fetch(String path) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(6))
                    .header("User-Agent", "unbora/1.0")
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("Busca de cidade falhou: HTTP {}", response.statusCode());
                return List.of();
            }
            return parse(objectMapper.readTree(response.body()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return List.of();
        } catch (Exception e) {
            log.warn("Busca de cidade indisponivel: {}", e.getMessage());
            return List.of();
        }
    }

    static List<CitySuggestion> parse(JsonNode root) {
        Map<String, CitySuggestion> unique = new LinkedHashMap<>();
        for (JsonNode feature : root.path("features")) {
            JsonNode properties = feature.path("properties");
            JsonNode position = feature.path("geometry").path("coordinates");
            String city = properties.path("name").asText("").trim();
            if (city.isEmpty() || position.size() < 2) continue;
            String region = properties.path("state").asText("").trim();
            String country = properties.path("country").asText("").trim();
            String label = region.isEmpty() ? city + ", " + country : city + ", " + region + ", " + country;
            // GeoJSON vem como [longitude, latitude]
            unique.putIfAbsent(city + "|" + region + "|" + country, new CitySuggestion(
                    city, region, country, label, position.get(1).asDouble(), position.get(0).asDouble()));
        }
        return List.copyOf(unique.values());
    }
}
