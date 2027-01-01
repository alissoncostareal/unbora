package com.unbora.api.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;

@Service
public class GooglePlacesDiscoveryService {

    private static final Logger log = LoggerFactory.getLogger(GooglePlacesDiscoveryService.class);

    private static final String CATALOG_ID = "osm-(node|way|relation)-\\d{1,19}|ovt-[0-9a-f-]{36}";

    private final String googlePlacesKey;
    private final JdbcTemplate jdbcTemplate;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final Map<String, String> directPhotoCache = new ConcurrentHashMap<>();

    /** Com o catalogo proprio ligado, nenhuma busca vai ao Google, nem como reserva. */
    @Value("${unbora.catalog.url:}")
    private String catalogUrl = "";

    private final java.util.concurrent.Semaphore photoSlots = new java.util.concurrent.Semaphore(40);

    public boolean usesCatalog() {
        return catalogUrl != null && !catalogUrl.isBlank();
    }

    void setCatalogUrl(String catalogUrl) {
        this.catalogUrl = catalogUrl;
    }

    public record DiscoveredPlace(
            String name,
            String displayName,
            String formattedAddress,
            String placeId,
            Double latitude,
            Double longitude,
            Double rating,
            Integer userRatingCount,
            Boolean openNow,
            String primaryType,
            List<String> types,
            String googleMapsUri,
            String editorialSummary,
            String photoUrl,
            String priceLevel
    ) {}

    @Autowired
    public GooglePlacesDiscoveryService(
            @Value("${unbora.google.places-api-key:}") String googlePlacesKey,
            @Autowired(required = false) JdbcTemplate jdbcTemplate
    ) {
        this.googlePlacesKey = googlePlacesKey != null ? googlePlacesKey.trim() : "";
        this.jdbcTemplate = jdbcTemplate;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(6))
                .build();
        this.objectMapper = new ObjectMapper();
        log.info("[PhotoCache] GooglePlacesDiscoveryService inicializado. jdbcTemplate={}", jdbcTemplate != null);
    }

    public GooglePlacesDiscoveryService(String googlePlacesKey) {
        this(googlePlacesKey, null);
    }

    public boolean isConfigured() {
        return usesCatalog() || !googlePlacesKey.isBlank();
    }

    /**
     * Busca dinâmica no Google Places para qualquer cidade do Brasil e do mundo.
     */
    public List<DiscoveredPlace> searchPlaces(
            String textQuery,
            Double latitude,
            Double longitude,
            Double radiusKm,
            String city,
            String country,
            int maxResults
    ) {
        if (!isConfigured()) {
            return List.of();
        }
        if (usesCatalog()) {
            return searchCatalog(textQuery, latitude, longitude, radiusKm, city, country, maxResults);
        }

        try {
            String effectiveQuery = textQuery;
            if (city != null && !city.isBlank() && !effectiveQuery.toLowerCase().contains(city.toLowerCase())) {
                effectiveQuery = effectiveQuery + " em " + city;
                if (country != null && !country.isBlank()) {
                    effectiveQuery = effectiveQuery + ", " + country;
                }
            }

            Map<String, Object> requestBody = new HashMap<>();
            requestBody.put("textQuery", effectiveQuery);
            requestBody.put("languageCode", "pt-BR");
            requestBody.put("maxResultCount", Math.min(maxResults > 0 ? maxResults : 20, 20));

            if (latitude != null && longitude != null && !latitude.isNaN() && !longitude.isNaN()) {
                double km = radiusKm != null && radiusKm > 0 ? radiusKm : 30.0;
                double dLat = km / 111.0;
                double dLng = km / (111.0 * Math.max(0.2, Math.cos(Math.toRadians(latitude))));
                requestBody.put("locationRestriction", Map.of(
                        "rectangle", Map.of(
                                "low", Map.of("latitude", latitude - dLat, "longitude", longitude - dLng),
                                "high", Map.of("latitude", latitude + dLat, "longitude", longitude + dLng)
                        )
                ));
            }

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("https://places.googleapis.com/v1/places:searchText"))
                    .header("Content-Type", "application/json")
                    .header("X-Goog-Api-Key", googlePlacesKey)
                    .header("X-Goog-FieldMask", "places.id,places.displayName,places.formattedAddress,places.location,places.rating,places.userRatingCount,places.currentOpeningHours,places.primaryType,places.types,places.googleMapsUri,places.photos,places.priceLevel")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(requestBody)))
                    .timeout(Duration.ofSeconds(6))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.debug("Google Places searchText returned HTTP {}: {}", response.statusCode(), response.body());
                return List.of();
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode places = root.path("places");
            if (!places.isArray() || places.isEmpty()) {
                return List.of();
            }

            List<DiscoveredPlace> results = new ArrayList<>();
            for (JsonNode p : places) {
                String placeId = p.path("id").asText("");
                String displayName = p.path("displayName").path("text").asText("");
                String formattedAddress = p.path("formattedAddress").asText("");
                Double lat = p.path("location").has("latitude") ? p.path("location").path("latitude").asDouble() : null;
                Double lng = p.path("location").has("longitude") ? p.path("location").path("longitude").asDouble() : null;
                Double rating = p.has("rating") ? p.path("rating").asDouble() : 4.6;
                Integer userRatingCount = p.has("userRatingCount") ? p.path("userRatingCount").asInt() : 0;
                Boolean openNow = p.path("currentOpeningHours").has("openNow") ? p.path("currentOpeningHours").path("openNow").asBoolean() : null;
                String primaryType = p.path("primaryType").asText("");
                String googleMapsUri = p.path("googleMapsUri").asText("");
                String editorialSummary = p.path("editorialSummary").path("text").asText("");
                String priceLevel = p.path("priceLevel").asText("");
                if (priceLevel.isBlank()) priceLevel = null;

                List<String> types = new ArrayList<>();
                if (p.path("types").isArray()) {
                    for (JsonNode t : p.path("types")) {
                        types.add(t.asText());
                    }
                }

                // Seleciona a melhor foto real do estabelecimento
                String photoUrl = null;
                JsonNode photos = p.path("photos");
                if (photos.isArray() && !photos.isEmpty()) {
                    String selectedPhotoName = null;
                    for (JsonNode photo : photos) {
                        int width = photo.path("widthPx").asInt(0);
                        int height = photo.path("heightPx").asInt(0);
                        String name = photo.path("name").asText(null);
                        if (name != null && !name.isBlank()) {
                            if (width >= height && width >= 600) {
                                selectedPhotoName = name;
                                break;
                            }
                        }
                    }
                    if (selectedPhotoName == null) {
                        selectedPhotoName = photos.get(0).path("name").asText(null);
                    }
                    if (selectedPhotoName != null && !selectedPhotoName.isBlank()) {
                        // Verifica se já está em cache persistente (PostgreSQL / RAM)
                        String cachedDirectUri = getCachedPhotoUri(selectedPhotoName);
                        if (cachedDirectUri != null && !cachedDirectUri.isBlank()) {
                            photoUrl = cachedDirectUri;
                        } else {
                            photoUrl = "https://places.googleapis.com/v1/" + selectedPhotoName + "/media?maxHeightPx=720&maxWidthPx=960&key=" + URLEncoder.encode(googlePlacesKey, StandardCharsets.UTF_8);
                        }
                    }
                }

                if (displayName != null && !displayName.isBlank()) {
                    results.add(new DiscoveredPlace(
                            displayName,
                            displayName,
                            formattedAddress,
                            placeId,
                            lat,
                            lng,
                            rating,
                            userRatingCount,
                            openNow,
                            primaryType,
                            types,
                            googleMapsUri,
                            editorialSummary,
                            photoUrl,
                            priceLevel
                    ));
                }
            }

            return results;
        } catch (Exception e) {
            log.warn("Erro ao buscar locais no Google Places: {}", e.getMessage());
            return List.of();
        }
    }

    /** Lugares crus do catalogo, com horario de funcionamento, para a home do site. Lista vazia sem catalogo. */
    public JsonNode catalogPlaces(String query, Double latitude, Double longitude, String city, String country) {
        if (!usesCatalog() || city == null || city.isBlank()) return objectMapper.createArrayNode();
        try {
            StringBuilder url = new StringBuilder(catalogUrl.replaceAll("/+$", ""))
                    .append("/places/search?limit=50&radiusKm=15&city=").append(URLEncoder.encode(city, StandardCharsets.UTF_8))
                    .append("&q=").append(URLEncoder.encode(query == null ? "" : query, StandardCharsets.UTF_8));
            if (country != null && !country.isBlank()) {
                url.append("&country=").append(URLEncoder.encode(country, StandardCharsets.UTF_8));
            }
            if (latitude != null && longitude != null && !latitude.isNaN() && !longitude.isNaN()) {
                url.append("&lat=").append(latitude).append("&lng=").append(longitude);
            }
            HttpResponse<String> response = httpClient.send(
                    HttpRequest.newBuilder(URI.create(url.toString())).timeout(Duration.ofSeconds(8)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 200) return objectMapper.readTree(response.body());
            log.warn("Catalogo respondeu HTTP {}", response.statusCode());
        } catch (Exception e) {
            log.warn("Catalogo indisponivel: {}", e.getMessage());
        }
        return objectMapper.createArrayNode();
    }

    /** Nome e cidade de um lugar do catalogo. */
    public record CatalogName(String name, String city) {}

    public Optional<CatalogName> catalogName(String placeId) {
        if (!usesCatalog() || placeId == null || !placeId.matches(CATALOG_ID)) return Optional.empty();
        try {
            HttpResponse<String> response = httpClient.send(
                    HttpRequest.newBuilder(URI.create(catalogUrl.replaceAll("/+$", "") + "/places/" + placeId + "/name"))
                            .timeout(Duration.ofSeconds(5)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) return Optional.empty();
            JsonNode place = objectMapper.readTree(response.body());
            return Optional.of(new CatalogName(place.path("name").asText(), place.path("city").asText()));
        } catch (Exception e) {
            log.warn("Nome do lugar indisponivel no catalogo: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /** Foto de um lugar. Credito e pagina vem nulos quando a foto e do site do proprio lugar. */
    public record PlacePhoto(String url, String credit, String page) {}

    /** Foto do proprio lugar, achada pelo catalogo no site dele ou na Wikimedia. Sem custo. */
    public Optional<PlacePhoto> catalogPhoto(String placeId) {
        if (!usesCatalog() || placeId == null || !placeId.matches(CATALOG_ID)) return Optional.empty();
        // cada espera ocupa uma thread da API: acima do limite, o lugar aparece sem foto
        if (!photoSlots.tryAcquire()) return Optional.empty();
        try {
            HttpResponse<String> response = httpClient.send(
                    HttpRequest.newBuilder(URI.create(catalogUrl.replaceAll("/+$", "") + "/places/" + placeId + "/photo"))
                            .timeout(Duration.ofSeconds(15)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) return Optional.empty();
            JsonNode photo = objectMapper.readTree(response.body());
            String url = photo.path("url").asText("");
            return url.startsWith("https://") ? Optional.of(new PlacePhoto(url, photo.path("credit").asText(null), photo.path("page").asText(null))) : Optional.empty();
        } catch (Exception e) {
            log.warn("Foto do catalogo indisponivel: {}", e.getMessage());
            return Optional.empty();
        } finally {
            photoSlots.release();
        }
    }

    /** Instagram ou Facebook do lugar, para quem quer ver as fotos que ele publica. */
    public Optional<String> catalogSocial(String placeId) {
        if (!usesCatalog() || placeId == null || !placeId.matches(CATALOG_ID)) return Optional.empty();
        try {
            HttpResponse<String> response = httpClient.send(
                    HttpRequest.newBuilder(URI.create(catalogUrl.replaceAll("/+$", "") + "/places/" + placeId + "/social"))
                            .timeout(Duration.ofSeconds(5)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) return Optional.empty();
            String url = objectMapper.readTree(response.body()).path("url").asText("");
            return url.startsWith("https://") ? Optional.of(url) : Optional.empty();
        } catch (Exception e) {
            log.warn("Rede social do catalogo indisponivel: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private List<DiscoveredPlace> searchCatalog(
            String textQuery, Double latitude, Double longitude, Double radiusKm, String city, String country, int maxResults
    ) {
        if (city == null || city.isBlank()) return List.of();
        try {
            StringBuilder url = new StringBuilder(catalogUrl.replaceAll("/+$", ""))
                    .append("/places/search?city=").append(URLEncoder.encode(city, StandardCharsets.UTF_8))
                    .append("&q=").append(URLEncoder.encode(textQuery == null ? "" : textQuery, StandardCharsets.UTF_8))
                    .append("&limit=").append(maxResults > 0 ? maxResults : 20);
            if (country != null && !country.isBlank()) {
                url.append("&country=").append(URLEncoder.encode(country, StandardCharsets.UTF_8));
            }
            if (latitude != null && longitude != null && !latitude.isNaN() && !longitude.isNaN()) {
                url.append("&lat=").append(latitude).append("&lng=").append(longitude)
                        .append("&radiusKm=").append(radiusKm != null && radiusKm > 0 ? radiusKm : 30.0);
            }
            HttpResponse<String> response = httpClient.send(
                    HttpRequest.newBuilder(URI.create(url.toString())).timeout(Duration.ofSeconds(3)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                log.warn("Catalogo respondeu HTTP {}", response.statusCode());
                return List.of();
            }
            List<DiscoveredPlace> results = new ArrayList<>();
            for (JsonNode p : objectMapper.readTree(response.body())) {
                String name = p.path("name").asText("");
                String address = p.path("address").asText("");
                String type = p.path("type").asText("");
                String mapsUri = "https://www.google.com/maps/search/?api=1&query="
                        + URLEncoder.encode(name + " " + address, StandardCharsets.UTF_8);
                // sem nota, avaliacoes, "aberto agora", preco ou foto: o catalogo nao tem, e nao se inventa
                results.add(new DiscoveredPlace(name, name, address, p.path("id").asText(""),
                        p.path("latitude").asDouble(), p.path("longitude").asDouble(),
                        null, null, null, type, List.of(type), mapsUri, "", null, null));
            }
            return results;
        } catch (Exception e) {
            log.warn("Catalogo indisponivel: {}", e.getMessage());
            return List.of();
        }
    }

    /**
     * Resolve a URL de foto do Google Places para a URL final direta (lh3.googleusercontent.com).
     * Aplica arquitetura Fetch-Once-Serve-Forever com cache persistente no PostgreSQL.
     */
    public String resolveDirectPhotoUrl(String mediaUrl) {
        if (mediaUrl == null || mediaUrl.isBlank() || !mediaUrl.contains("places.googleapis.com")) {
            return mediaUrl;
        }

        String photoKey = extractPhotoKey(mediaUrl);

        // 1. Verifica cache rápido em memória
        String memoryCached = directPhotoCache.get(mediaUrl);
        if (memoryCached != null) return memoryCached;
        if (photoKey != null) {
            String keyCached = directPhotoCache.get(photoKey);
            if (keyCached != null) return keyCached;
        }

        // 2. Verifica cache persistente no PostgreSQL
        if (photoKey != null) {
            String dbCached = getCachedPhotoUri(photoKey);
            if (dbCached != null && !dbCached.isBlank()) {
                directPhotoCache.put(mediaUrl, dbCached);
                directPhotoCache.put(photoKey, dbCached);
                return dbCached;
            }
        }

        // 3. Chamada única ao endpoint do Google com skipHttpRedirect
        try {
            String currentUrl = withCurrentKey(mediaUrl);
            String requestUrl = currentUrl.contains("skipHttpRedirect=")
                    ? currentUrl
                    : currentUrl + "&skipHttpRedirect=true";
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(requestUrl))
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return mediaUrl;
            }
            String photoUri = objectMapper.readTree(response.body()).path("photoUri").asText("");
            if (photoUri.isBlank() || !photoUri.startsWith("http")) {
                return mediaUrl;
            }

            // 4. Salva permanentemente no cache
            directPhotoCache.put(mediaUrl, photoUri);
            if (photoKey != null) {
                saveCachedPhotoUri(photoKey, photoUri);
            }
            return photoUri;
        } catch (Exception e) {
            log.debug("Falha ao resolver foto do Places: {}", e.getMessage());
            return mediaUrl;
        }
    }

    /** URLs salvas guardam a chave da época; depois de uma troca, só a chave atual funciona. */
    String withCurrentKey(String mediaUrl) {
        if (googlePlacesKey.isBlank()) return mediaUrl;
        return mediaUrl.replaceAll("([?&]key=)[^&]*",
                "$1" + Matcher.quoteReplacement(URLEncoder.encode(googlePlacesKey, StandardCharsets.UTF_8)));
    }

    public String extractPhotoKey(String mediaUrl) {
        if (mediaUrl == null || mediaUrl.isBlank()) return null;
        int v1Idx = mediaUrl.indexOf("/v1/");
        int mediaIdx = mediaUrl.indexOf("/media");
        if (v1Idx != -1 && mediaIdx > v1Idx) {
            return mediaUrl.substring(v1Idx + 4, mediaIdx);
        }
        return mediaUrl;
    }

    public String getCachedPhotoUri(String photoKey) {
        if (photoKey == null || photoKey.isBlank()) return null;
        String mem = directPhotoCache.get(photoKey);
        if (mem != null) return mem;

        if (jdbcTemplate == null) return null;
        try {
            List<String> list = jdbcTemplate.query(
                    "SELECT photo_uri FROM place_photo_cache WHERE photo_key = ?",
                    (rs, rowNum) -> rs.getString("photo_uri"),
                    photoKey
            );
            if (!list.isEmpty() && list.get(0) != null && !list.get(0).isBlank()) {
                String uri = list.get(0);
                directPhotoCache.put(photoKey, uri);
                return uri;
            }
        } catch (Exception e) {
            log.debug("[PhotoCache] Falha na leitura DB cache para {}: {}", photoKey, e.getMessage());
        }
        return null;
    }

    private void saveCachedPhotoUri(String photoKey, String photoUri) {
        if (photoKey == null || photoKey.isBlank() || photoUri == null || photoUri.isBlank()) return;
        directPhotoCache.put(photoKey, photoUri);
        if (jdbcTemplate == null) return;
        try {
            jdbcTemplate.update(
                    """
                    INSERT INTO place_photo_cache (photo_key, photo_uri, updated_at)
                    VALUES (?, ?, CURRENT_TIMESTAMP)
                    ON CONFLICT (photo_key) DO UPDATE SET
                        photo_uri = EXCLUDED.photo_uri,
                        updated_at = CURRENT_TIMESTAMP
                    """,
                    photoKey, photoUri
            );
            log.info("[PhotoCache] Gravado no banco para {}: {}", photoKey, photoUri.length() > 50 ? photoUri.substring(0, 50) + "..." : photoUri);
        } catch (Exception e) {
            log.warn("[PhotoCache] Falha na gravação DB cache para {}: {}", photoKey, e.getMessage());
        }
    }
}
