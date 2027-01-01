package com.unbora.api.ai;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Optional;

/**
 * Guarda o que os termos do Google permitem (o codigo do lugar, nunca a foto) e quanto da cota
 * gratis do mes ja foi usado. Sem banco nao ha contagem, e sem contagem nao ha chamada paga.
 */
@Repository
public class GooglePhotoStore {

    /** O mes de cobranca do Google vira a meia-noite do Pacifico. */
    private static final ZoneId BILLING_ZONE = ZoneId.of("America/Los_Angeles");

    /** googleId nulo: ja procuramos e o Google nao tem este lugar. */
    public record Match(String googleId) {
    }

    private final JdbcTemplate jdbc;

    public GooglePhotoStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Match> match(String placeId) {
        return jdbc.query("""
                SELECT google_id FROM google_place_match
                WHERE place_id = ? AND (google_id IS NOT NULL OR checked_at > now() - interval '90 days')
                """, (rs, row) -> new Match(rs.getString(1)), placeId).stream().findFirst();
    }

    public void saveMatch(String placeId, String googleId) {
        jdbc.update("""
                INSERT INTO google_place_match (place_id, google_id, checked_at) VALUES (?, ?, now())
                ON CONFLICT (place_id) DO UPDATE SET google_id = excluded.google_id, checked_at = now()
                """, placeId, googleId);
    }

    public boolean hasBudget(String kind, int limit) {
        Integer used = jdbc.queryForObject(
                "SELECT coalesce(max(used), 0) FROM google_usage WHERE month = ? AND kind = ?", Integer.class, month(), kind);
        return used != null && used < limit;
    }

    /** Conta uma chamada antes de ela acontecer; false quando o limite do mes acabou. Uma instrucao so: nao passa do limite nem com chamadas juntas. */
    public boolean spend(String kind, int limit) {
        if (limit <= 0) return false;
        return jdbc.update("""
                INSERT INTO google_usage (month, kind, used) VALUES (?, ?, 1)
                ON CONFLICT (month, kind) DO UPDATE SET used = google_usage.used + 1 WHERE google_usage.used < ?
                """, month(), kind, limit) == 1;
    }

    private static String month() {
        return YearMonth.now(BILLING_ZONE).toString();
    }
}
