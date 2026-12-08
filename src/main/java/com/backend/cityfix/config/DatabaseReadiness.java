package com.backend.cityfix.config;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.StatementCallback;
import org.springframework.stereotype.Component;

@Component("dbHealthIndicator")
public class DatabaseReadiness implements HealthIndicator {
    private final JdbcTemplate db;

    public DatabaseReadiness(JdbcTemplate db) {
        this.db = db;
    }

    @Override
    public Health health() {
        try {
            db.execute((StatementCallback<Boolean>) statement -> {
                statement.setQueryTimeout(3);
                return statement.execute("SELECT 1");
            });
            return Health.up().build();
        } catch (DataAccessException failure) {
            return Health.down().build();
        }
    }
}
