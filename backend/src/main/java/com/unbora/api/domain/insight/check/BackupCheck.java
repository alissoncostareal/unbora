package com.unbora.api.domain.insight.check;

import jakarta.annotation.PostConstruct;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/** A rotina de backup roda fora da API (deploy/vps/backup) e escreve o resultado em job_runs. */
@Component
@Order(6)
class BackupCheck implements SystemCheck {

    private static final Duration MAX_AGE = Duration.ofHours(30);

    private final JdbcTemplate jdbc;

    BackupCheck(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @PostConstruct
    void createTable() {
        jdbc.execute("CREATE TABLE IF NOT EXISTS job_runs (name text PRIMARY KEY, ok boolean NOT NULL, detail text, at timestamptz NOT NULL)");
    }

    @Override
    public String name() {
        return "Backup do banco";
    }

    @Override
    public Result check() {
        return jdbc.query("SELECT ok, detail, at FROM job_runs WHERE name = 'backup'", row ->
                row.next() ? judge(row.getBoolean(1), row.getString(2), row.getTimestamp(3).toInstant(), Instant.now())
                        : Result.off("nenhum registrado"));
    }

    static Result judge(boolean worked, String detail, Instant at, Instant now) {
        long hours = Duration.between(at, now).toHours();
        String text = (hours < 1 ? "há menos de 1 hora" : "há " + hours + " h") + ": " + detail;
        return worked && at.isAfter(now.minus(MAX_AGE)) ? Result.ok(text) : Result.down(text);
    }
}
