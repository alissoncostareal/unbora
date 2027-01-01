package com.unbora.api.domain.insight;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Tempo de resposta das rotas e das telas, somado por hora. Junta na memoria e grava uma vez por minuto. */
@Component
public class TimingStore {

    public static final String API = "api";

    private static final Logger log = LoggerFactory.getLogger(TimingStore.class);
    private static final int MAX_NAMES = 2000;
    private static final int KEEP_DAYS = 30;

    private record Key(Instant hour, String source, String name, int bucket) {}

    private static final class Sum {
        long hits;
        long errors;
        long totalMs;
    }

    public record Timing(String name, long hits, long errors, long averageMs, long p50Ms, long p95Ms) {}

    private final JdbcTemplate jdbc;
    private final Map<Key, Sum> waiting = new ConcurrentHashMap<>();

    public TimingStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostConstruct
    void createTable() {
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS timing_hours (
                  hour timestamptz NOT NULL, source text NOT NULL, name text NOT NULL, bucket smallint NOT NULL,
                  hits bigint NOT NULL, errors bigint NOT NULL, total_ms bigint NOT NULL,
                  PRIMARY KEY (hour, source, name, bucket))
                """);
    }

    public void record(String source, String name, long ms, boolean error) {
        Key key = new Key(Instant.now().truncatedTo(ChronoUnit.HOURS), source, name, Durations.bucket(ms));
        if (waiting.size() >= MAX_NAMES && !waiting.containsKey(key)) return;
        waiting.compute(key, (k, sum) -> {
            Sum next = sum == null ? new Sum() : sum;
            next.hits++;
            next.totalMs += ms;
            if (error) next.errors++;
            return next;
        });
    }

    @Scheduled(fixedDelayString = "PT1M", initialDelayString = "PT1M")
    @PreDestroy
    public void flush() {
        for (Key key : new ArrayList<>(waiting.keySet())) {
            Sum sum = waiting.remove(key);
            if (sum == null) continue;
            try {
                jdbc.update("""
                        INSERT INTO timing_hours (hour, source, name, bucket, hits, errors, total_ms) VALUES (?, ?, ?, ?, ?, ?, ?)
                        ON CONFLICT (hour, source, name, bucket) DO UPDATE SET hits = timing_hours.hits + excluded.hits,
                          errors = timing_hours.errors + excluded.errors, total_ms = timing_hours.total_ms + excluded.total_ms
                        """, Timestamp.from(key.hour()), key.source(), key.name(), key.bucket(), sum.hits, sum.errors, sum.totalMs);
            } catch (RuntimeException e) {
                // medicao perdida nao pode derrubar nada
                log.warn("Medicao de tempo nao foi gravada: {}", e.getMessage());
                return;
            }
        }
    }

    @Scheduled(fixedDelayString = "PT12H", initialDelayString = "PT10M")
    void forgetOld() {
        jdbc.update("DELETE FROM timing_hours WHERE hour < now() - make_interval(days => ?)", KEEP_DAYS);
    }

    /** Do mais lento para o mais rapido, pelo p95. */
    public List<Timing> since(String source, int hours) {
        Map<String, long[]> counts = new LinkedHashMap<>();
        Map<String, Sum> sums = new LinkedHashMap<>();
        jdbc.query("""
                SELECT name, bucket, sum(hits), sum(errors), sum(total_ms) FROM timing_hours
                WHERE source = ? AND hour >= date_trunc('hour', now()) - make_interval(hours => ?) GROUP BY name, bucket
                """, row -> {
            String name = row.getString(1);
            counts.computeIfAbsent(name, n -> new long[Durations.LIMITS.length + 1])[row.getInt(2)] += row.getLong(3);
            Sum sum = sums.computeIfAbsent(name, n -> new Sum());
            sum.hits += row.getLong(3);
            sum.errors += row.getLong(4);
            sum.totalMs += row.getLong(5);
        }, source, hours);
        return sums.entrySet().stream().map(one -> {
            Sum sum = one.getValue();
            long[] buckets = counts.get(one.getKey());
            return new Timing(one.getKey(), sum.hits, sum.errors, sum.totalMs / Math.max(1, sum.hits),
                    Durations.percentile(buckets, 0.5), Durations.percentile(buckets, 0.95));
        }).sorted(Comparator.comparingLong(Timing::p95Ms).reversed()).toList();
    }

    public record Hour(Instant hour, long hits, long errors, long averageMs) {}

    public List<Hour> byHour(String source, int hours) {
        return jdbc.query("""
                SELECT hour, sum(hits), sum(errors), sum(total_ms) / greatest(sum(hits), 1) FROM timing_hours
                WHERE source = ? AND hour >= date_trunc('hour', now()) - make_interval(hours => ?) GROUP BY hour ORDER BY hour
                """, (row, n) -> new Hour(row.getTimestamp(1).toInstant(), row.getLong(2), row.getLong(3), row.getLong(4)), source, hours);
    }
}
