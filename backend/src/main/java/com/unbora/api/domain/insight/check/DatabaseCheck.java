package com.unbora.api.domain.insight.check;

import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Order(1)
class DatabaseCheck implements SystemCheck {

    private final JdbcTemplate jdbc;

    DatabaseCheck(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public String name() {
        return "Banco de dados";
    }

    @Override
    public Result check() {
        return Result.ok(jdbc.queryForObject("SELECT pg_size_pretty(pg_database_size(current_database()))", String.class));
    }
}
