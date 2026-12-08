package com.backend.cityfix.demo;

import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration
@Profile("demo")
@EnableScheduling
@EnableConfigurationProperties(DemoSettings.class)
class DemoConfiguration {
    private static final Logger log = LoggerFactory.getLogger(DemoConfiguration.class);
    private static final String DATABASE_MARK = "CityFix demo sandbox only";

    @Bean
    ThreadPoolTaskScheduler taskScheduler() {
        var scheduler = new ThreadPoolTaskScheduler();
        scheduler.setThreadNamePrefix("demo-scheduler-");
        scheduler.setErrorHandler(failure -> log.warn("Falló una tarea programada de la demo ({})",
                failure.getClass().getSimpleName()));
        return scheduler;
    }

    @Bean
    FlywayMigrationStrategy demoMigrationStrategy() {
        return DemoConfiguration::migrate;
    }

    static MigrateResult migrate(Flyway flyway) {
        verifyDatabase(new JdbcTemplate(flyway.getConfiguration().getDataSource()));
        return flyway.migrate();
    }

    @Bean
    @DependsOnDatabaseInitialization
    ApplicationRunner demoStartupCleanup(DemoSessions sessions) {
        return args -> sessions.cleanup();
    }

    static void verifyDatabase(JdbcTemplate db) {
        boolean dedicated = Boolean.TRUE.equals(db.queryForObject("""
                SELECT starts_with(datname, 'cityfix_demo_')
                    AND shobj_description(oid, 'pg_database') = ?
                FROM pg_database WHERE datname = current_database()
                """, Boolean.class, DATABASE_MARK));
        if (!dedicated) {
            throw new IllegalStateException("La demo requiere una base dedicada y marcada explícitamente");
        }
        // Check the conventional data tables independently so this also works before the first migration.
        for (String table : new String[]{"usuarios", "reclamos"}) {
            if (db.queryForObject("SELECT to_regclass(?)::text", String.class, "public." + table) != null
                    && Boolean.TRUE.equals(db.queryForObject(
                    "SELECT EXISTS (SELECT 1 FROM public." + table + ")", Boolean.class))) {
                throw new IllegalStateException("La base de demostración contiene datos convencionales");
            }
        }
    }
}
