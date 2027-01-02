package com.unbora.api.ai;

import com.unbora.api.ai.dto.ActivityItemDto;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/** O que tira um lugar da lista: atividade pedida, teto de gasto e recusa da pessoa. Sem estado. */
final class PlaceFilters {

    private PlaceFilters() {}

    static String placeHaystack(GooglePlacesDiscoveryService.DiscoveredPlace place) {
        String types = place.types() == null ? "" : String.join(" ", place.types());
        return fold((place.displayName() == null ? "" : place.displayName()) + " "
                + (place.primaryType() == null ? "" : place.primaryType()) + " " + types);
    }

    static boolean matchesActivities(String haystack, List<ActivityItemDto> activities) {
        if (activities == null || activities.isEmpty()) return true;
        String hay = haystack == null ? "" : haystack;
        for (ActivityItemDto activity : activities) {
            String label = fold((activity.label() == null ? "" : activity.label()) + " "
                    + (activity.searchHint() == null ? "" : activity.searchHint()));
            if (label.contains("caf") && containsAny(hay, "cafe", "coffee", "padaria", "brunch", "bakery", "confeit", "doce", "panificadora", "espresso", "bistro")) return true;
            if ((label.contains("mus") || label.contains("show")) && containsAny(hay, "bar", "pub", "music", "show", "night", "live", "balada", "festa", "clube", "choperia")) return true;
            if (label.contains("natureza") && containsAny(hay, "parque", "park", "trilha", "jardim", "natureza", "mirante", "lago", "bosque", "verde", "praca")) return true;
            if ((label.contains("gastro") || label.contains("comida")) && containsAny(hay, "restaur", "bistr", "food", "meal", "gastro", "pizza", "hamburg", "sushi", "grill", "churras", "culinaria", "barraca", "lanch", "snack", "petisc", "espet", "pastel", "padar", "comida", "peixe", "boteco", "bar")) return true;
            if (label.contains("cultura") && containsAny(hay, "museu", "museum", "teatro", "theater", "cultur", "galeria", "art", "histor", "cinema", "centro cultural")) return true;
            if (label.contains("game") && containsAny(hay, "game", "jogo", "boliche", "bowling", "fliper", "arcade", "escape", "diversao")) return true;
            if (label.contains("praia") && containsAny(hay, "praia", "beach", "orla", "quiosque", "barraca", "mar")) return true;
            if (label.contains("cinema") && containsAny(hay, "cinema", "movie", "filme", "cine")) return true;
        }
        return false;
    }

    static Double budgetCeiling(String sentir) {
        if (sentir == null || sentir.isBlank() || sentir.toLowerCase(Locale.ROOT).contains("sem teto")) return null;
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("gastar até (\\d+) reais").matcher(sentir);
        if (!matcher.find()) return null;
        return Double.parseDouble(matcher.group(1));
    }

    static boolean fitsBudget(String priceLevel, Double budgetReais) {
        if (budgetReais == null || budgetReais >= 300 || priceLevel == null || priceLevel.isBlank()) return true;
        String level = priceLevel.toUpperCase(Locale.ROOT);
        int ceiling = 400;
        if (level.contains("FREE") || level.contains("INEXPENSIVE")) ceiling = 50;
        else if (level.contains("MODERATE")) ceiling = 120;
        else if (level.contains("VERY")) ceiling = 400;
        else if (level.contains("EXPENSIVE")) ceiling = 220;
        return ceiling <= budgetReais + 40;
    }

    static boolean isDismissed(Set<String> dismissed, String placeId, String name) {
        if (dismissed == null || dismissed.isEmpty()) return false;
        if (placeId != null && !placeId.isBlank() && dismissed.contains(placeId.trim())) return true;
        if (name != null && !name.isBlank()) {
            String trimmed = name.trim();
            if (dismissed.contains(trimmed)) return true;
            if (dismissed.contains(trimmed.toLowerCase(Locale.ROOT))) return true;
        }
        return false;
    }

    private static boolean containsAny(String hay, String... needles) {
        for (String needle : needles) {
            if (hay.contains(needle)) return true;
        }
        return false;
    }

    static String fold(String value) {
        if (value == null || value.isBlank()) return "";
        return java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
