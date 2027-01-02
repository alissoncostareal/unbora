package com.unbora.api.domain.insight.log;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Guarda no banco o log dos outros servicos. O da API ja chega por {@link LogCapture}. */
@Component
class ServiceLogCollector {

    private static final Logger log = LoggerFactory.getLogger(ServiceLogCollector.class);
    private static final String API = "unbora-backend";
    private static final int LINES = 1000;
    /** Verificacoes de saude do proprio Kubernetes: uma a cada poucos segundos, sem nada a dizer. */
    private static final Pattern NOISE = Pattern.compile("kube-probe|/health\\b");
    private static final Pattern ERROR = Pattern.compile("\\b(?:ERROR|FATAL|PANIC|CRITICAL)\\b|\\[(?:error|crit|alert|emerg)]|\"level\":\"error\"");
    private static final Pattern WARN = Pattern.compile("\\bWARN(?:ING)?\\b|\\[warn(?:ing)?]|\"level\":\"warn");

    private final ClusterLogs cluster;
    private final LogStore logs;
    private final Map<String, Instant> read = new HashMap<>();

    ServiceLogCollector(ClusterLogs cluster, LogStore logs) {
        this.cluster = cluster;
        this.logs = logs;
    }

    @Scheduled(fixedDelayString = "PT20S", initialDelayString = "PT30S")
    void collect() {
        if (!cluster.available()) return;
        try {
            for (ClusterLogs.Service service : cluster.services()) {
                if (!API.equals(service.name())) collect(service);
            }
        } catch (RuntimeException e) {
            log.warn("Servicos nao foram lidos: {}", e.getMessage());
        }
    }

    private void collect(ClusterLogs.Service service) {
        try {
            // depois de um reinicio da API, continua de onde o banco parou
            Instant last = read.containsKey(service.pod()) ? read.get(service.pod()) : logs.lastOf(service.name());
            for (String line : cluster.since(service, last, LINES)) {
                int space = line.indexOf(' ');
                Instant at = space < 0 ? null : time(line.substring(0, space));
                // o Kubernetes corta por segundo inteiro: as primeiras linhas podem ja ter sido guardadas
                if (at == null || (last != null && !at.isAfter(last))) continue;
                read.put(service.pod(), at);
                String text = line.substring(space + 1).strip();
                if (text.isEmpty() || NOISE.matcher(text).find()) continue;
                logs.add(at, new LogEntry(LogEntry.Kind.SERVICE, level(text), service.name(), text, null, null, null, null, null));
            }
        } catch (RuntimeException e) {
            // um servico parado nao impede a leitura dos outros
            log.debug("{} nao foi lido: {}", service.name(), e.getMessage());
        }
    }

    private static LogEntry.Level level(String text) {
        if (ERROR.matcher(text).find()) return LogEntry.Level.ERROR;
        return WARN.matcher(text).find() ? LogEntry.Level.WARN : LogEntry.Level.INFO;
    }

    /** Em microssegundos, a precisao do banco. */
    private static Instant time(String value) {
        try {
            return Instant.parse(value).truncatedTo(ChronoUnit.MICROS);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
