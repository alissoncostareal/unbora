package com.unbora.catalog;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Converte a resposta do Overpass em lugares. Os tipos seguem os nomes que o backend ja usa. */
final class OsmMapper {

    private static final Map<String, String> TYPES = Map.ofEntries(
            Map.entry("restaurant", "restaurant"),
            Map.entry("fast_food", "fast_food_restaurant"),
            Map.entry("cafe", "cafe"),
            Map.entry("ice_cream", "ice_cream_shop"),
            Map.entry("bar", "bar"),
            Map.entry("pub", "bar"),
            Map.entry("nightclub", "night_club"),
            Map.entry("cinema", "movie_theater"),
            Map.entry("theatre", "performing_arts_theater"),
            Map.entry("arts_centre", "cultural_center"),
            Map.entry("park", "park"),
            Map.entry("beach_resort", "beach"),
            Map.entry("museum", "museum"),
            Map.entry("gallery", "art_gallery"),
            Map.entry("attraction", "tourist_attraction"),
            Map.entry("viewpoint", "tourist_attraction")
    );

    private OsmMapper() {}

    static List<Place> map(JsonNode root, String city) {
        List<Place> places = new ArrayList<>();
        for (JsonNode element : root.path("elements")) {
            JsonNode tags = element.path("tags");
            String name = tags.path("name").asText("").trim();
            String type = Stream.of("amenity", "leisure", "tourism")
                    .map(key -> TYPES.get(tags.path(key).asText("")))
                    .filter(value -> value != null)
                    .findFirst()
                    .orElse(null);
            // nodes trazem lat/lon; ways e relations trazem "center"
            JsonNode position = element.has("center") ? element.path("center") : element;
            if (name.isEmpty() || type == null || !position.has("lat") || !position.has("lon")) continue;

            places.add(new Place(
                    "osm-" + element.path("type").asText() + "-" + element.path("id").asLong(),
                    city,
                    name,
                    type,
                    text(tags, "cuisine"),
                    address(tags, city),
                    position.path("lat").asDouble(),
                    position.path("lon").asDouble(),
                    text(tags, "opening_hours"),
                    website(tags),
                    null, null, null, null,
                    wikidata(tags)
            ));
        }
        return places;
    }

    private static String website(JsonNode tags) {
        String site = text(tags, "website");
        return site != null ? site : text(tags, "contact:website");
    }

    private static String wikidata(JsonNode tags) {
        String item = tags.path("wikidata").asText("").split(";")[0].trim();
        return item.matches("Q\\d{1,12}") ? item : null;
    }

    private static String address(JsonNode tags, String city) {
        String street = Stream.of(text(tags, "addr:street"), text(tags, "addr:housenumber"))
                .filter(value -> value != null)
                .collect(Collectors.joining(", "));
        return Stream.of(street, text(tags, "addr:suburb"), city)
                .filter(value -> value != null && !value.isBlank())
                .collect(Collectors.joining(" - "));
    }

    private static String text(JsonNode tags, String key) {
        String value = tags.path(key).asText("").trim();
        return value.isEmpty() ? null : value;
    }
}
