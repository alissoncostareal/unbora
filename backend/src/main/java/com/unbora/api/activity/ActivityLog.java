package com.unbora.api.activity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Registro de uso. So log: nada consome esses eventos, entao nao passam por fila. */
@Service
public class ActivityLog {

    private static final Logger log = LoggerFactory.getLogger(ActivityLog.class);

    public void publishUserActivity(UserActivityEvent event) {
        log.debug("[atividade] {} userId={}", event.eventType(), event.userId());
    }

    public void publishRecommendation(RecommendationEvent event) {
        log.debug("[recomendacao] {} cidade={} resultados={}", event.eventType(), event.city(), event.resultsCount());
    }

    public void publishImageEnrichment(ImageEnrichmentEvent event) {
        log.debug("[imagem] local={}", event.venue());
    }
}
