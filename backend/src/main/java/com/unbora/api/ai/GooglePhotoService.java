package com.unbora.api.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.unbora.api.ai.GooglePlacesDiscoveryService.PlacePhoto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.text.Normalizer;
import java.time.Duration;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Semaphore;
import java.util.stream.Collectors;

/**
 * Foto do Google Maps para o lugar que alguem abriu e que nao tem foto propria.
 * A foto nunca e guardada: so o codigo do lugar. Cada foto conta no limite do mes, que cabe na
 * cota gratis do Google (1.000 fotos); acabou o limite, o lugar aparece sem foto.
 */
@Service
public class GooglePhotoService {

    private static final Logger log = LoggerFactory.getLogger(GooglePhotoService.class);
    /** Achar o lugar pelo nome usa outra cota gratis, de 5.000 por mes; fica abaixo dela. */
    static final int SEARCHES_PER_MONTH = 4000;
    /** Distancia maxima, em km, entre o ponto do mapa aberto e o do Google. */
    private static final double NEAR_KM = 0.2;
    /** Palavras que dizem o tipo, nao o nome: "Bar do Ze" e "Restaurante do Ze" ficam so com "ze". */
    private static final Set<String> GENERIC = Set.of(
            "restaurante", "restaurant", "ristorante", "bar", "cafe", "cafeteria", "coffee", "pizzaria", "pizzeria", "pizza",
            "lanchonete", "padaria", "churrascaria", "hamburgueria", "pub", "bistro", "the", "de", "da", "do", "das", "dos",
            "del", "la", "el", "los", "las", "le", "les", "di", "e", "y", "and", "o", "a", "os", "as");

    private final GooglePlacesDiscoveryService places;
    private final GooglePhotoStore store;
    private final String key;
    private final int photosPerMonth;
    private final String google;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private final ObjectMapper mapper = new ObjectMapper();
    private final Semaphore slots = new Semaphore(10);

    @Autowired
    public GooglePhotoService(GooglePlacesDiscoveryService places, GooglePhotoStore store,
                              @Value("${unbora.google.places-api-key:}") String key,
                              @Value("${unbora.google.photos-per-month:1000}") int photosPerMonth) {
        this(places, store, key, photosPerMonth, "https://places.googleapis.com/v1/");
    }

    GooglePhotoService(GooglePlacesDiscoveryService places, GooglePhotoStore store, String key, int photosPerMonth, String google) {
        this.places = places;
        this.store = store;
        this.key = key == null ? "" : key.trim();
        this.photosPerMonth = photosPerMonth;
        this.google = google;
    }

    public Optional<PlacePhoto> photo(String placeId) {
        if (key.isEmpty() || !slots.tryAcquire()) return Optional.empty();
        try {
            JsonNode place = places.catalogPlace(placeId).orElse(null);
            if (place == null || !place.path("photoUrl").asText("").isEmpty()) return Optional.empty();
            if (!store.hasBudget("photo", photosPerMonth)) return Optional.empty();
            String googleId = googleId(place);
            return googleId == null ? Optional.empty() : photoOf(placeId, googleId);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (Exception e) {
            // a mensagem do Google pode trazer a chave: so o tipo do erro vai para o log
            log.warn("Foto do Google indisponivel: {}", e.getClass().getSimpleName());
            return Optional.empty();
        } finally {
            slots.release();
        }
    }

    private String googleId(JsonNode place) throws IOException, InterruptedException {
        String placeId = place.path("id").asText();
        Optional<GooglePhotoStore.Match> known = store.match(placeId);
        if (known.isPresent()) return known.get().googleId();
        if (!store.spend("search", SEARCHES_PER_MONTH)) return null;

        double lat = place.path("latitude").asDouble();
        double lng = place.path("longitude").asDouble();
        double dLat = NEAR_KM / 111.0;
        double dLng = NEAR_KM / (111.0 * Math.max(0.1, Math.cos(Math.toRadians(lat))));
        String name = place.path("name").asText();
        Response found = send(request("places:searchText", "places.id,places.displayName")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(Map.of(
                        "textQuery", name, "pageSize", 5,
                        "locationRestriction", Map.of("rectangle", Map.of(
                                "low", Map.of("latitude", lat - dLat, "longitude", lng - dLng),
                                "high", Map.of("latitude", lat + dLat, "longitude", lng + dLng))))))));
        if (found.status != 200) {
            log.warn("Busca no Google respondeu HTTP {}", found.status);
            return null;
        }
        String googleId = null;
        for (JsonNode candidate : found.body.path("places")) {
            if (sameName(name, candidate.path("displayName").path("text").asText(""), place.path("city").asText(""))) {
                googleId = candidate.path("id").asText(null);
                break;
            }
        }
        store.saveMatch(placeId, googleId);
        return googleId;
    }

    private Optional<PlacePhoto> photoOf(String placeId, String googleId) throws IOException, InterruptedException {
        // pedir so id e fotos e gratis; o que se paga e a imagem
        Response details = send(request("places/" + googleId, "id,photos").GET());
        if (details.status == 404) store.saveMatch(placeId, null);
        if (details.status != 200) return Optional.empty();
        JsonNode photo = choose(details.body.path("photos"));
        if (photo == null || !store.spend("photo", photosPerMonth)) return Optional.empty();

        Response media = send(request(photo.path("name").asText() + "/media?maxWidthPx=1200&skipHttpRedirect=true", null).GET());
        String url = media.body.path("photoUri").asText("");
        if (media.status != 200 || !url.startsWith("https://")) return Optional.empty();
        String page = photo.path("googleMapsUri").asText("");
        return Optional.of(new PlacePhoto(url, credit(photo), page.startsWith("https://") ? page : null));
    }

    /** A primeira deitada e com bom tamanho; senao a primeira da lista do Google. */
    static JsonNode choose(JsonNode photos) {
        for (JsonNode photo : photos) {
            int width = photo.path("widthPx").asInt();
            if (width >= 800 && width >= photo.path("heightPx").asInt()) return photo;
        }
        return photos.isEmpty() ? null : photos.get(0);
    }

    /** O Google exige o autor e o texto "Google Maps", sem traducao. */
    static String credit(JsonNode photo) {
        String authors = "";
        for (JsonNode author : photo.path("authorAttributions")) {
            String name = author.path("displayName").asText("").trim();
            if (!name.isEmpty()) authors += name + ", ";
        }
        return authors + "Google Maps";
    }

    /**
     * O Google devolve vizinhos quando nao acha o nome. Foto do lugar errado e pior que nenhuma:
     * os nomes precisam ser iguais, ou um conter o outro em pelo menos duas palavras.
     */
    static boolean sameName(String ours, String theirs, String city) {
        Set<String> a = words(ours);
        Set<String> b = words(theirs);
        if (a.isEmpty() || b.isEmpty()) return false;
        if (a.equals(b)) return true;
        Set<String> ignored = words(city);
        ignored.addAll(GENERIC);
        a.removeAll(ignored);
        b.removeAll(ignored);
        if (a.isEmpty() || b.isEmpty()) return false;
        if (a.equals(b)) return true;
        Set<String> small = a.size() <= b.size() ? a : b;
        return small.size() >= 2 && (small == a ? b : a).containsAll(small);
    }

    private static Set<String> words(String text) {
        String plain = Normalizer.normalize(text == null ? "" : text, Normalizer.Form.NFD).replaceAll("\\p{Mn}", "")
                .toLowerCase(Locale.ROOT).replaceAll("['’`]", "");
        return Arrays.stream(plain.split("[^\\p{L}\\p{N}\\p{Mc}]+")).filter(word -> !word.isEmpty())
                .collect(Collectors.toSet());
    }

    private HttpRequest.Builder request(String path, String fields) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(google + path))
                .timeout(Duration.ofSeconds(6)).header("X-Goog-Api-Key", key);
        return fields == null ? builder : builder.header("X-Goog-FieldMask", fields);
    }

    private record Response(int status, JsonNode body) {
    }

    private Response send(HttpRequest.Builder request) throws IOException, InterruptedException {
        HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
        return new Response(response.statusCode(),
                response.statusCode() == 200 ? mapper.readTree(response.body()) : mapper.createObjectNode());
    }
}
