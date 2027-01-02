package com.unbora.api.activity;

import com.unbora.api.domain.insight.log.LogEntry;
import com.unbora.api.domain.insight.log.LogStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

/** O que as pessoas fazem, para o registro do painel. Leva o id da conta, nunca nome, e-mail ou IP. */
@Service
public class ActivityLog {

    private static final Logger log = LoggerFactory.getLogger(ActivityLog.class);

    private final LogStore logs;

    public ActivityLog(LogStore logs) {
        this.logs = logs;
    }

    public void publishUserActivity(UserActivityEvent event) {
        boolean lockout = "SECURITY_BRUTE_FORCE_LOCKOUT".equals(event.eventType());
        // no bloqueio o id e o e-mail digitado, que pode nem ser de uma conta
        add(lockout ? LogEntry.Level.WARN : LogEntry.Level.INFO, event.platform(), describe(event.eventType()), lockout ? null : event.userId());
    }

    public void publishRecommendation(RecommendationEvent event) {
        boolean feedback = event.eventType().startsWith("FEEDBACK_");
        add(LogEntry.Level.INFO, "sugestões", describe(event.eventType()) + ": "
                + (feedback ? event.topResultName() : event.city() + ", " + event.resultsCount() + " resultados"), null);
    }

    public void publishImageEnrichment(ImageEnrichmentEvent event) {
        log.debug("[imagem] local={}", event.venue());
    }

    private void add(LogEntry.Level level, String source, String message, String actor) {
        logs.add(new LogEntry(LogEntry.Kind.PERSON, level, source, message, null, actor, null, null, MDC.get(LogEntry.REQUEST_ID)));
    }

    private static String describe(String type) {
        return switch (type) {
            case "USER_REGISTERED" -> "Conta criada";
            case "GOOGLE_REGISTER" -> "Conta criada com o Google";
            case "MERCHANT_REGISTERED" -> "Conta de lojista criada";
            case "USER_UPGRADED_TO_MERCHANT" -> "Conta virou lojista";
            case "USER_LOGGED_IN" -> "Entrou na conta";
            case "GOOGLE_LOGIN" -> "Entrou com o Google";
            case "USER_CHECKIN" -> "Registrou uma visita";
            case "SECURITY_BRUTE_FORCE_LOCKOUT" -> "Acesso bloqueado por excesso de tentativas de senha";
            case "RECOMMENDATION_GENERATED" -> "Sugestão feita";
            case "RECOMMENDATION_GENERATED_CACHE_HIT" -> "Sugestão feita com resposta guardada";
            case "PERSONALIZED_RECOMMENDATION_GENERATED" -> "Sugestão feita pelo histórico";
            case "SEARCH_PERFORMED" -> "Busca feita";
            case "SEARCH_PERFORMED_CACHE_HIT" -> "Busca feita com resposta guardada";
            case "EVENTS_DISCOVERED" -> "Agenda da cidade consultada";
            case "FEEDBACK_LIKE" -> "Curtiu um lugar";
            case "FEEDBACK_UNLIKE" -> "Tirou a curtida de um lugar";
            case "FEEDBACK_DISLIKE" -> "Recusou um lugar";
            case "FEEDBACK_RATE" -> "Avaliou um lugar";
            default -> type;
        };
    }
}
