package com.unbora.catalog;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Bares, cafes e restaurantes da Overture Maps, base aberta e mundial, com site e rede social. Sem chave e sem custo. */
@Component
class Overture {

    private static final int PARALLEL = 4;
    /** Abaixo disso ha muito lugar fechado ou cadastrado errado. */
    private static final double MIN_CONFIDENCE = 0.75;
    private static final Pattern RELEASE = Pattern.compile("<Prefix>(tiles/\\d{4}-\\d{2}-\\d{2}\\.\\d+/)</Prefix>");
    private static final Map<String, String> TYPES = Map.ofEntries(
            Map.entry("restaurant", "restaurant"), Map.entry("casual_eatery", "restaurant"),
            Map.entry("fast_food_restaurant", "fast_food_restaurant"), Map.entry("food_truck_stand", "fast_food_restaurant"),
            Map.entry("cafe", "cafe"), Map.entry("coffee_shop", "cafe"), Map.entry("smoothie_juice_bar", "cafe"),
            Map.entry("bar", "bar"), Map.entry("pub", "bar"), Map.entry("lounge", "bar"), Map.entry("brewery", "bar"),
            Map.entry("dance_club", "night_club"), Map.entry("nightclub", "night_club"),
            Map.entry("ice_cream_shop", "ice_cream_shop"), Map.entry("dessert_shop", "ice_cream_shop"));

    private final String bucket;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    private record Ranked(Place place, double confidence) {
    }

    Overture(@Value("${catalog.overture-url}") String bucket, ObjectMapper json) {
        this.bucket = bucket;
        this.json = json;
    }

    /** Lugares no alcance da regiao, os mais confiaveis primeiro. */
    List<Place> around(Region center, String city) throws IOException, InterruptedException {
        PmTiles map = new PmTiles(http, URI.create(bucket + latestRelease() + "places.pmtiles"));
        double dLat = Region.IMPORT_RADIUS_KM / 111.0;
        double dLng = dLat / Math.max(0.1, Math.cos(Math.toRadians(center.lat())));
        int side = 1 << map.zoom;
        int top = row(Math.min(85, center.lat() + dLat), side);
        int bottom = row(Math.max(-85, center.lat() - dLat), side);
        int left = (int) Math.floor((center.lng() - dLng + 180) / 360 * side);
        int right = (int) Math.floor((center.lng() + dLng + 180) / 360 * side);

        List<Ranked> found = new ArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(PARALLEL);
        try {
            List<Future<List<Ranked>>> tiles = new ArrayList<>();
            for (int x = left; x <= right; x++) {
                for (int y = top; y <= bottom; y++) {
                    // o mapa da a volta no fim do mundo
                    int column = Math.floorMod(x, side);
                    int row = y;
                    tiles.add(pool.submit(() -> {
                        byte[] tile = map.tile(column, row);
                        return tile == null ? List.of() : MapPoints.read(tile, "place", map.zoom, column, row).stream()
                                .map(point -> place(point, city)).filter(Objects::nonNull).toList();
                    }));
                }
            }
            for (Future<List<Ranked>> tile : tiles) found.addAll(tile.get());
        } catch (ExecutionException e) {
            throw new IOException("Overture: " + e.getCause(), e.getCause());
        } finally {
            pool.shutdownNow();
        }
        return found.stream()
                .filter(one -> Ranker.distanceKm(center.lat(), center.lng(), one.place()) <= Region.IMPORT_RADIUS_KM)
                .sorted(Comparator.comparingDouble((Ranked one) -> -one.confidence()).thenComparing(one -> one.place().id()))
                .map(Ranked::place).toList();
    }

    private Ranked place(MapPoints.Point point, String city) {
        Map<String, String> tags = point.tags();
        String type = TYPES.get(tags.getOrDefault("basic_category", ""));
        String id = tags.getOrDefault("id", "");
        String name = tags.getOrDefault("@name", "").trim();
        if (type == null || name.isEmpty() || !id.matches("[0-9a-f-]{36}")) return null;
        if (!tags.getOrDefault("operating_status", "open").equals("open")) return null;
        double confidence = Double.parseDouble(tags.getOrDefault("confidence", "0"));
        if (confidence < MIN_CONFIDENCE) return null;

        JsonNode address = parse(tags.get("addresses")).path(0);
        String locality = address.path("locality").asText("").trim();
        String street = address.path("freeform").asText("").trim();
        String town = locality.isEmpty() ? city : locality;
        List<String> links = Stream.concat(texts(tags.get("websites")), texts(tags.get("socials"))).toList();
        return new Ranked(new Place("ovt-" + id, town, name, type, null,
                Stream.of(street, town).filter(part -> !part.isEmpty()).reduce((a, b) -> a + " - " + b).orElse(null),
                point.lat(), point.lng(), null,
                links.stream().filter(link -> !SitePhotos.isSocial(link)).findFirst().orElse(null),
                null, null, null, social(links).orElse(null), null), confidence);
    }

    /** O Instagram primeiro: e onde os lugares mais publicam foto. */
    static Optional<String> social(List<String> links) {
        return Stream.of("instagram", "facebook").flatMap(site -> links.stream()
                        .map(link -> link.trim().replaceFirst("(?i)^http://", "https://"))
                        .filter(link -> link.matches("(?i)https://([a-z-]+\\.)?" + site + "\\.com/[\\w.%/?=&-]+")))
                .findFirst();
    }

    private Stream<String> texts(String array) {
        List<String> texts = new ArrayList<>();
        for (JsonNode item : parse(array)) if (!item.asText("").isBlank()) texts.add(item.asText().trim());
        return texts.stream();
    }

    private JsonNode parse(String text) {
        try {
            return json.readTree(text == null || text.isEmpty() ? "[]" : text);
        } catch (JsonProcessingException e) {
            return json.createArrayNode();
        }
    }

    private static int row(double lat, int side) {
        double angle = Math.toRadians(lat);
        double y = (1 - Math.log(Math.tan(angle) + 1 / Math.cos(angle)) / Math.PI) / 2 * side;
        return Math.clamp((long) Math.floor(y), 0, side - 1);
    }

    /** Sai uma versao por mes, e as antigas sao apagadas. */
    private String latestRelease() throws IOException, InterruptedException {
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(bucket + "?list-type=2&prefix=tiles/&delimiter=/"))
                .timeout(Duration.ofSeconds(20)).build(), HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IOException("Overture HTTP " + response.statusCode());
        return RELEASE.matcher(response.body()).results().map(found -> found.group(1)).max(Comparator.naturalOrder())
                .orElseThrow(() -> new IOException("Overture sem versao"));
    }
}
