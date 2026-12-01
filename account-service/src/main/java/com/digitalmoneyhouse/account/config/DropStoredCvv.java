package com.digitalmoneyhouse.account.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class DropStoredCvv implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    public DropStoredCvv(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            jdbcTemplate.execute("ALTER TABLE cards DROP COLUMN cvv");
        } catch (RuntimeException ignored) {
            // La columna ya no existe o la tabla todavía no fue creada.
        }
    }
}
