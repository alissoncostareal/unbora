package com.unbora.api.domain.insight;

import jakarta.annotation.PostConstruct;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * O que as pessoas fazem com os lugares: abrir, salvar, ver como chegar. Serve para sugerir melhor e para mostrar
 * resultado ao lojista. Nao guarda IP, posicao nem o texto digitado na busca.
 */
@Component
public class UsageStore {

    /** Quanto cada passo diz sobre o gosto da pessoa. Zero: conta no uso, mas nao no gosto. */
    static final Map<String, Integer> EVENTS = Map.ofEntries(
            Map.entry("OPEN", 0), Map.entry("KIND", 1), Map.entry("PLACE_VIEW", 1), Map.entry("SOCIAL", 2), Map.entry("WEBSITE", 2),
            Map.entry("SAVE", 4), Map.entry("UNSAVE", -4), Map.entry("SHARE", 3), Map.entry("DIRECTIONS", 5), Map.entry("VISITED", 5),
            Map.entry("SPONSORED_VIEW", 0), Map.entry("SPONSORED_CLICK", 0));
    static final Set<String> SOURCES = Set.of("app", "site");
    private static final int KEEP_DAYS = 365;

    public record Event(String event, String placeId, String kind, String city) {}
    public record Count(String name, long count) {}
    public record Day(LocalDate day, long people, long places, long directions) {}
    public record Report(long people, long signedIn, Map<String, Long> events, List<Count> cities, List<Count> kinds,
                         List<Count> placesViewed, List<Count> placesVisited, List<Day> days) {}

    private final JdbcTemplate jdbc;

    public UsageStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostConstruct
    void createTable() {
        jdbc.execute("""
                CREATE TABLE IF NOT EXISTS usage_events (
                  id bigserial PRIMARY KEY, at timestamptz NOT NULL DEFAULT now(), source text NOT NULL, device text NOT NULL,
                  user_id text, event text NOT NULL, place_id text, kind text, city text)
                """);
        jdbc.execute("CREATE INDEX IF NOT EXISTS usage_events_at ON usage_events (at)");
        jdbc.execute("CREATE INDEX IF NOT EXISTS usage_events_user ON usage_events (user_id, at) WHERE user_id IS NOT NULL");
        jdbc.execute("CREATE INDEX IF NOT EXISTS usage_events_place ON usage_events (place_id, at) WHERE place_id IS NOT NULL");
    }

    void save(String source, String device, String userId, List<Event> events) {
        jdbc.batchUpdate("INSERT INTO usage_events (source, device, user_id, event, place_id, kind, city) VALUES (?, ?, ?, ?, ?, ?, ?)",
                events, events.size(), (row, one) -> {
                    row.setString(1, source);
                    row.setString(2, device);
                    row.setString(3, userId);
                    row.setString(4, one.event());
                    row.setString(5, one.placeId());
                    row.setString(6, one.kind());
                    row.setString(7, one.city());
                });
    }

    /** Gosto por tipo de lugar, de 0 a 1. O que foi feito ha um mes vale metade. */
    public Map<String, Double> taste(String userId) {
        Map<String, Double> raw = new LinkedHashMap<>();
        jdbc.query("""
                SELECT kind, event, sum(power(0.5, extract(epoch FROM now() - at) / 2592000.0)) FROM usage_events
                WHERE user_id = ? AND kind IS NOT NULL AND at > now() - interval '180 days' GROUP BY kind, event
                """, row -> {
            raw.merge(row.getString(1), EVENTS.getOrDefault(row.getString(2), 0) * row.getDouble(3), Double::sum);
        }, userId);
        double top = raw.values().stream().mapToDouble(Double::doubleValue).max().orElse(0);
        Map<String, Double> taste = new LinkedHashMap<>();
        if (top <= 0) return taste;
        raw.entrySet().stream().filter(one -> one.getValue() > 0).sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .forEach(one -> taste.put(one.getKey(), Math.round(one.getValue() / top * 100) / 100.0));
        return taste;
    }

    public void forget(String userId) {
        jdbc.update("DELETE FROM usage_events WHERE user_id = ?", userId);
    }

    @Scheduled(fixedDelayString = "PT12H", initialDelayString = "PT12M")
    void forgetOld() {
        jdbc.update("DELETE FROM usage_events WHERE at < now() - make_interval(days => ?)", KEEP_DAYS);
    }

    Report report(int days) {
        Map<String, Long> events = new LinkedHashMap<>();
        jdbc.query("SELECT event, count(*) FROM usage_events WHERE at > now() - make_interval(days => ?) GROUP BY event ORDER BY 2 DESC",
                row -> { events.put(row.getString(1), row.getLong(2)); }, days);
        Long people = jdbc.queryForObject("SELECT count(DISTINCT device) FROM usage_events WHERE at > now() - make_interval(days => ?)", Long.class, days);
        Long signedIn = jdbc.queryForObject("SELECT count(DISTINCT user_id) FROM usage_events WHERE at > now() - make_interval(days => ?)", Long.class, days);
        List<Day> perDay = jdbc.query("""
                SELECT (at AT TIME ZONE 'America/Fortaleza')::date, count(DISTINCT device), count(*) FILTER (WHERE event = 'PLACE_VIEW'),
                       count(*) FILTER (WHERE event = 'DIRECTIONS')
                FROM usage_events WHERE at > now() - make_interval(days => ?) GROUP BY 1 ORDER BY 1
                """, (row, n) -> new Day(row.getObject(1, LocalDate.class), row.getLong(2), row.getLong(3), row.getLong(4)), days);
        return new Report(people == null ? 0 : people, signedIn == null ? 0 : signedIn, events,
                top("city", "event = 'PLACE_VIEW'", days), top("kind", "event = 'PLACE_VIEW'", days),
                top("place_id", "event = 'PLACE_VIEW'", days), top("place_id", "event = 'DIRECTIONS'", days), perDay);
    }

    /** column e condition sao sempre textos fixos desta classe. */
    private List<Count> top(String column, String condition, int days) {
        return jdbc.query("SELECT " + column + ", count(*) FROM usage_events WHERE " + condition + " AND " + column
                        + " IS NOT NULL AND at > now() - make_interval(days => ?) GROUP BY 1 ORDER BY 2 DESC, 1 LIMIT 10",
                (row, n) -> new Count(row.getString(1), row.getLong(2)), days);
    }
}
