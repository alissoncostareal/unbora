package com.unbora.catalog;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Ordena os lugares para uma frase em portugues, como "melhores cafeterias em Fortaleza". */
final class Ranker {

    // inicio da palavra -> tipos que ela pede
    private static final Map<String, Set<String>> INTENTS = Map.ofEntries(
            Map.entry("restaurante", Set.of("restaurant")),
            Map.entry("gastronom", Set.of("restaurant")),
            Map.entry("bistro", Set.of("restaurant")),
            Map.entry("cafe", Set.of("cafe")),
            Map.entry("docer", Set.of("cafe", "ice_cream_shop")),
            Map.entry("sorvet", Set.of("ice_cream_shop")),
            Map.entry("bar", Set.of("bar")),
            Map.entry("gastrobar", Set.of("bar")),
            Map.entry("coquetel", Set.of("bar")),
            Map.entry("balada", Set.of("night_club", "bar")),
            Map.entry("noturna", Set.of("night_club", "bar")),
            Map.entry("musica", Set.of("bar", "night_club")),
            Map.entry("parque", Set.of("park")),
            Map.entry("natureza", Set.of("park", "beach")),
            Map.entry("livre", Set.of("park", "beach")),
            Map.entry("praia", Set.of("beach")),
            Map.entry("cultura", Set.of("museum", "cultural_center", "performing_arts_theater", "art_gallery")),
            Map.entry("museu", Set.of("museum")),
            Map.entry("cinema", Set.of("movie_theater")),
            Map.entry("turistic", Set.of("tourist_attraction", "museum"))
    );

    private record Scored(Place place, double score) {}

    /** O que a frase pede: tipos de lugar e palavras que podem estar no nome. So letras de a a z e numeros. */
    record Request(Set<String> types, List<String> names) {}

    private Ranker() {}

    static Request request(String query) {
        List<String> words = Arrays.stream(fold(query).split("[^a-z0-9]+"))
                .filter(word -> word.length() > 2)
                .toList();
        Set<String> wanted = words.stream()
                .flatMap(word -> INTENTS.entrySet().stream()
                        .filter(intent -> matches(word, intent.getKey()))
                        .flatMap(intent -> intent.getValue().stream()))
                .collect(Collectors.toSet());
        return new Request(wanted, nameWords(words));
    }

    static List<Place> rank(List<Place> places, String query, Double lat, Double lng, Double radiusKm, int limit) {
        Request request = request(query);
        Set<String> wanted = request.types();
        List<String> names = request.names();
        boolean located = lat != null && lng != null;

        // sem categoria no pedido ("pizza"), vale quem cita a palavra; se ninguem citar, vale tudo
        boolean anyMention = wanted.isEmpty() && places.stream().anyMatch(place -> mentions(place, names));

        return places.stream()
                .filter(place -> !located || radiusKm == null || distanceKm(lat, lng, place) <= radiusKm)
                .filter(place -> wanted.isEmpty()
                        ? !anyMention || mentions(place, names)
                        : wanted.contains(place.type()) || mentions(place, names))
                // a nota e calculada uma vez por lugar, e nao a cada comparacao
                .map(place -> new Scored(place, score(place, names, wanted, located ? distanceKm(lat, lng, place) : 0)))
                .sorted(Comparator.comparingDouble((Scored scored) -> -scored.score()).thenComparing(scored -> scored.place().name()))
                .limit(limit)
                .map(Scored::place)
                .toList();
    }

    /** Mudou a nota aqui, mude tambem em PlaceRepository.best, que faz a primeira escolha no banco. */
    private static double score(Place place, List<String> words, Set<String> wanted, double km) {
        double score = 0;
        if (wanted.contains(place.type())) score += 10;
        if (mentions(place, words)) score += 5;
        // cadastro mais completo costuma ser lugar mais conhecido e conferido
        if (place.openingHours() != null) score += 2;
        if (place.website() != null) score += 2;
        if (place.photoUrl() != null) score += 2;
        if (place.social() != null) score += 1;
        if (place.address() != null && place.address().contains(",")) score += 1;
        return score - km * 0.3;
    }

    /** Alguma das palavras aparece no nome ou na cozinha do lugar. */
    private static boolean mentions(Place place, List<String> words) {
        if (words.isEmpty()) return false;
        String text = " " + fold(place.name() + " " + (place.cuisine() == null ? "" : place.cuisine().replace('_', ' ')));
        return words.stream().anyMatch(word -> text.contains(" " + word));
    }

    /** Palavras que podem estar no nome de um lugar: sem as de categoria e as genericas. */
    private static List<String> nameWords(List<String> words) {
        return words.stream()
                .filter(word -> word.length() > 3 && INTENTS.keySet().stream().noneMatch(key -> matches(word, key)))
                .filter(word -> !Set.of("melhores", "lugares", "para", "sair", "especiais").contains(word))
                .toList();
    }

    private static boolean matches(String word, String key) {
        // "bar" so casa com "bar" e "bares": senao "barato" viraria pedido de bar
        return key.equals("bar") ? word.equals("bar") || word.equals("bares") : word.startsWith(key);
    }

    static double distanceKm(double lat, double lng, Place place) {
        double dLat = (place.latitude() - lat) * 111.0;
        double dLng = (place.longitude() - lng) * 111.0 * Math.cos(Math.toRadians(lat));
        return Math.sqrt(dLat * dLat + dLng * dLng);
    }

    private static String fold(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }
}
