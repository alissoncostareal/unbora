package com.unbora.catalog;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/** Diz se dois nomes, em pontos proximos, sao do mesmo lugar. */
final class PlaceNames {

    /** Palavras que dizem o tipo, nao o nome: "Bar do Ze" e "Restaurante do Ze" ficam so com "ze". */
    private static final Set<String> GENERIC = Set.of(
            "restaurante", "restaurant", "ristorante", "bar", "cafe", "cafeteria", "coffee", "pizzaria", "pizzeria", "pizza",
            "lanchonete", "padaria", "churrascaria", "hamburgueria", "pub", "bistro", "the", "de", "da", "do", "das", "dos",
            "del", "la", "el", "los", "las", "le", "les", "di", "e", "y", "and", "o", "a", "os", "as");

    private PlaceNames() {
    }

    /** Iguais, ou um contendo o outro em pelo menos duas palavras: "Central" nao e a "Farmacia Central". */
    static boolean same(String ours, String theirs, String city) {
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
}
