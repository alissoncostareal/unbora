package com.unbora.api.domain.insight.log;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicLong;

/** Guarda o registro do sistema. Quem escreve nunca espera o banco: a fila e gravada em lotes. */
@Component
public class LogStore {

    private static final Logger log = LoggerFactory.getLogger(LogStore.class);
    private static final int QUEUE = 5000;
    private static final int BATCH = 500;
    private static final int KEEP_DAYS = 14;
    private static final int KEEP_TEAM_DAYS = 180;
    private static final int MAX_ROWS = 500_000;
    private static final int MESSAGE = 1000;
    private static final int DETAIL = 8000;

    private record Waiting(Instant at, LogEntry entry) {}

    public record Line(long id, Instant at, LogEntry.Kind kind, LogEntry.Level level, String source, String message, String detail,
                       String actor, Integer status, Long ms, String request) {}

    /** Campo nulo nao filtra. {@code before} pagina para tras. */
    public record Filter(LogEntry.Kind kind, LogEntry.Level level, String text, String request, Long before, int limit) {}

    private final JdbcTemplate jdbc;
    private final BlockingQueue<Waiting> waiting = new ArrayBlockingQueue<>(QUEUE);
    private final AtomicLong lost = new AtomicLong();

    public LogStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostConstruct
    void createTable() {
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS system_log (
                  id bigserial PRIMARY KEY, at timestamptz NOT NULL, kind text NOT NULL, level text NOT NULL, source text, message text NOT NULL,
                  detail text, actor text, status int, ms bigint, request text)
                """);
        jdbc.execute("CREATE INDEX IF NOT EXISTS system_log_kind ON system_log (kind, id DESC)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS system_log_problem ON system_log (level, id DESC) WHERE level <> 'INFO'");
        jdbc.execute("CREATE INDEX IF NOT EXISTS system_log_request ON system_log (request) WHERE request IS NOT NULL");
    }

    public void add(LogEntry entry) {
        add(Instant.now(), entry);
    }

    void add(Instant at, LogEntry entry) {
        // cheia: perder uma linha e melhor que segurar o pedido de alguem
        if (!waiting.offer(new Waiting(at, entry))) lost.incrementAndGet();
    }

    @Scheduled(fixedDelayString = "PT2S", initialDelayString = "PT5S")
    @PreDestroy
    public void flush() {
        long missing = lost.getAndSet(0);
        if (missing > 0) log.warn("Registro cheio: {} linhas nao foram guardadas", missing);
        List<Waiting> batch = new ArrayList<>(BATCH);
        while (waiting.drainTo(batch, BATCH) > 0) {
            try {
                jdbc.batchUpdate("""
                        INSERT INTO system_log (at, kind, level, source, message, detail, actor, status, ms, request)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """, batch.stream().map(LogStore::row).toList());
            } catch (RuntimeException e) {
                log.warn("Registro nao foi gravado, {} linhas perdidas: {}", batch.size(), e.getMessage());
                return;
            }
            batch.clear();
        }
    }

    private static Object[] row(Waiting one) {
        LogEntry entry = one.entry();
        return new Object[]{Timestamp.from(one.at()), entry.kind().name(), entry.level().name(), entry.source(),
                entry.message() == null ? "" : Redactor.clean(entry.message(), MESSAGE), Redactor.clean(entry.detail(), DETAIL),
                entry.actor(), entry.status(), entry.ms(), entry.request()};
    }

    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT15M")
    void forgetOld() {
        jdbc.update("DELETE FROM system_log WHERE at < now() - make_interval(days => CASE WHEN kind = 'TEAM' THEN ? ELSE ? END)", KEEP_TEAM_DAYS, KEEP_DAYS);
        jdbc.update("DELETE FROM system_log WHERE kind <> 'TEAM' AND id <= (SELECT max(id) FROM system_log) - ?", MAX_ROWS);
    }

    /** Ate onde o log de um servico ja foi guardado; nulo se nunca foi. */
    Instant lastOf(String service) {
        Timestamp last = jdbc.queryForObject("SELECT max(at) FROM system_log WHERE kind = 'SERVICE' AND source = ?", Timestamp.class, service);
        return last == null ? null : last.toInstant();
    }

    public List<Line> search(Filter filter) {
        StringBuilder sql = new StringBuilder("SELECT id, at, kind, level, source, message, detail, actor, status, ms, request FROM system_log WHERE true");
        List<Object> values = new ArrayList<>();
        if (filter.kind() != null) {
            sql.append(" AND kind = ?");
            values.add(filter.kind().name());
        }
        if (filter.level() == LogEntry.Level.ERROR) sql.append(" AND level = 'ERROR'");
        if (filter.level() == LogEntry.Level.WARN) sql.append(" AND level <> 'INFO'");
        if (filter.request() != null && !filter.request().isBlank()) {
            sql.append(" AND request = ?");
            values.add(filter.request());
        }
        if (filter.text() != null && !filter.text().isBlank()) {
            sql.append(" AND concat_ws(' ', message, source, actor, detail, status) ILIKE ?");
            values.add("%" + filter.text().trim().replaceAll("([\\\\%_])", "\\\\$1") + "%");
        }
        if (filter.before() != null) {
            sql.append(" AND id < ?");
            values.add(filter.before());
        }
        sql.append(" ORDER BY id DESC LIMIT ?");
        values.add(filter.limit());
        return jdbc.query(sql.toString(), (row, n) -> new Line(row.getLong("id"), row.getTimestamp("at").toInstant(),
                LogEntry.Kind.valueOf(row.getString("kind")), LogEntry.Level.valueOf(row.getString("level")), row.getString("source"),
                row.getString("message"), row.getString("detail"), row.getString("actor"), (Integer) row.getObject("status"),
                (Long) row.getObject("ms"), row.getString("request")), values.toArray());
    }
}
