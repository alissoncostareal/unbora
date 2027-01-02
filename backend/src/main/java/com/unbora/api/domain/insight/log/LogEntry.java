package com.unbora.api.domain.insight.log;

/** Uma linha do registro. {@code request} junta tudo o que aconteceu no mesmo pedido. */
public record LogEntry(Kind kind, Level level, String source, String message, String detail, String actor, Integer status, Long ms, String request) {

    public enum Kind { SYSTEM, REQUEST, PERSON, TEAM, SERVICE }

    public enum Level { INFO, WARN, ERROR }

    /** Campo do MDC e da requisicao com o codigo do pedido. */
    public static final String REQUEST_ID = "pedido";
}
