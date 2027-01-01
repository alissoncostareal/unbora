package com.unbora.api.domain.insight;

/** Tempos agrupados em faixas: guarda poucas linhas por hora e ainda permite estimar o "95% ate". */
final class Durations {

    /** Fim de cada faixa, em milissegundos. A ultima faixa nao tem fim. */
    static final int[] LIMITS = {10, 25, 50, 75, 100, 150, 200, 300, 400, 600, 800, 1000, 1500, 2000, 3000, 4000, 6000, 8000, 12000, 20000, 30000, 60000};

    private Durations() {}

    static int bucket(long ms) {
        int i = 0;
        while (i < LIMITS.length && ms > LIMITS[i]) i++;
        return i;
    }

    /** Estimativa dentro da faixa, em linha reta. Sem medicoes, devolve 0. */
    static long percentile(long[] counts, double share) {
        long total = 0;
        for (long count : counts) total += count;
        if (total == 0) return 0;
        double wanted = total * share;
        long before = 0;
        for (int i = 0; i < counts.length; i++) {
            if (counts[i] > 0 && before + counts[i] >= wanted) {
                int from = i == 0 ? 0 : LIMITS[i - 1];
                if (i >= LIMITS.length) return from;
                return Math.round(from + (LIMITS[i] - from) * (wanted - before) / counts[i]);
            }
            before += counts[i];
        }
        return LIMITS[LIMITS.length - 1];
    }
}
