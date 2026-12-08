package com.backend.cityfix.demo;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import org.flywaydb.core.Flyway;
import org.slf4j.LoggerFactory;

/** Runs the demo migrations as a standalone operation without starting the web service. */
public final class DemoMigration {
    private DemoMigration() {
    }

    public static void run() {
        try {
            var logging = (LoggerContext) LoggerFactory.getILoggerFactory();
            logging.getLogger("org.flywaydb").setLevel(Level.OFF);
            Flyway flyway = Flyway.configure()
                    .dataSource(required("CITYFIX_DEMO_DATABASE_URL"), required("CITYFIX_DEMO_DATABASE_USERNAME"),
                            required("CITYFIX_DEMO_DATABASE_PASSWORD"))
                    .locations("classpath:db/migration", "classpath:db/demo")
                    .defaultSchema("public")
                    .cleanDisabled(true)
                    .baselineOnMigrate(false)
                    .load();
            var result = DemoConfiguration.migrate(flyway);
            LoggerFactory.getLogger(DemoMigration.class).info("Migración demo verificada. Migraciones aplicadas: {}",
                    result.migrationsExecuted);
        } catch (RuntimeException failure) {
            // Driver errors can include connection details. The job output deliberately omits causes.
            throw new IllegalStateException("Falló la migración demo (" + failure.getClass().getSimpleName()
                    + "). Revisá la conexión, la marca de la base y los permisos.");
        }
    }

    private static String required(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Falta " + name);
        }
        return value;
    }
}
