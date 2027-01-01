package com.unbora.api.ai;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PlaceFiltersTest {

    @Test
    void leOTetoDeGastoDoPedido() {
        assertThat(PlaceFilters.budgetCeiling("quero gastar até 80 reais")).isEqualTo(80.0);
        assertThat(PlaceFilters.budgetCeiling("sem teto")).isNull();
        assertThat(PlaceFilters.budgetCeiling(null)).isNull();
    }

    @ParameterizedTest
    @CsvSource({"PRICE_LEVEL_INEXPENSIVE, 50, true", "PRICE_LEVEL_EXPENSIVE, 80, false", "PRICE_LEVEL_VERY_EXPENSIVE, 300, true", ", 10, true"})
    void comparaPrecoComOTeto(String level, double budget, boolean fits) {
        assertThat(PlaceFilters.fitsBudget(level, budget)).isEqualTo(fits);
    }

    @Test
    void recusaValePorIdOuPorNome() {
        assertThat(PlaceFilters.isDismissed(Set.of("osm-1"), "osm-1", "Bar")).isTrue();
        assertThat(PlaceFilters.isDismissed(Set.of("bar do ze"), null, "Bar do Ze")).isTrue();
        assertThat(PlaceFilters.isDismissed(Set.of("osm-1"), "osm-2", "Outro")).isFalse();
        assertThat(PlaceFilters.isDismissed(Set.of(), "osm-1", "Bar")).isFalse();
    }

    @Test
    void semAtividadeTudoPassa() {
        assertThat(PlaceFilters.matchesActivities("qualquer", List.of())).isTrue();
        assertThat(PlaceFilters.matchesActivities("qualquer", null)).isTrue();
    }
}
