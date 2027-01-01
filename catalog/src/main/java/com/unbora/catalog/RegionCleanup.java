package com.unbora.catalog;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * Mantem o banco pequeno em qualquer numero de cidades. Regiao parada sai com os lugares dela;
 * se alguem buscar de novo, volta do mapa aberto em segundos e as fotos sao procuradas outra vez.
 */
@Service
class RegionCleanup {

    private static final Logger log = LoggerFactory.getLogger(RegionCleanup.class);
    static final int MAX_IDLE_DAYS = 90;
    /** Uma regiao ocupa ate 3 MB com os lugares da Overture: o teto fica perto de 1,5 GB, num disco de 5 GB. */
    static final int MAX_REGIONS = 500;
    private static final int BATCH = 50;

    private final PlaceRepository repository;

    RegionCleanup(PlaceRepository repository) {
        this.repository = repository;
    }

    @Scheduled(initialDelayString = "PT10M", fixedDelayString = "PT1H")
    void dropIdleRegions() {
        for (String cell : repository.idleRegions(MAX_IDLE_DAYS, MAX_REGIONS, BATCH)) {
            log.info("Regiao {} sem uso: {} lugares apagados", cell, repository.dropRegion(cell));
        }
    }
}
