package com.unbora.catalog;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * O banco cresce com o uso ate um total de lugares. Passou dele, saem as regioes usadas ha mais tempo, com os lugares delas;
 * se alguem buscar de novo, voltam do mapa aberto em segundos e as fotos sao procuradas outra vez.
 */
@Service
class RegionCleanup {

    private static final Logger log = LoggerFactory.getLogger(RegionCleanup.class);
    /** Sem uso ha um ano, os dados ja estao velhos. */
    static final int MAX_IDLE_DAYS = 365;
    /** Perto de 2 GB, a 0,4 KB por lugar com os indices, num volume de 5 GB. */
    static final long MAX_PLACES = 5_000_000;
    private static final int BATCH = 50;

    private final PlaceRepository repository;

    RegionCleanup(PlaceRepository repository) {
        this.repository = repository;
    }

    @Scheduled(initialDelayString = "PT10M", fixedDelayString = "PT1H")
    void dropIdleRegions() {
        repository.idleRegions(MAX_IDLE_DAYS, BATCH).forEach(this::drop);
        long excess = repository.estimatedPlaces() - MAX_PLACES;
        if (excess <= 0) return;
        for (String cell : repository.idleRegions(1, BATCH)) {
            if (excess <= 0) return;
            excess -= drop(cell);
        }
    }

    private int drop(String cell) {
        int places = repository.dropRegion(cell);
        log.info("Regiao {} sem uso: {} lugares apagados", cell, places);
        return places;
    }
}
