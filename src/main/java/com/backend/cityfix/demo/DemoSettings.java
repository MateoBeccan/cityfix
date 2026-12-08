package com.backend.cityfix.demo;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

@ConfigurationProperties("cityfix.demo")
record DemoSettings(boolean enabled, boolean creationEnabled, String secret, Duration sessionTtl,
                    Duration tokenTtl, int maxActiveSessions, int maxClaims, int maxMutations,
                    int maxSwitches, int maxResets, Duration cleanupInterval) {
    DemoSettings {
        if (!enabled) {
            throw new IllegalStateException("El perfil demo requiere CITYFIX_DEMO_ENABLED=true");
        }
        if (secret == null || secret.isBlank() || secret.getBytes(StandardCharsets.UTF_8).length < 32
                || !within(sessionTtl, 2, 3600) || !within(tokenTtl, 2, 600)
                || tokenTtl.compareTo(sessionTtl) > 0 || !within(cleanupInterval, 1, 600)
                || !within(maxActiveSessions, 1, 20) || !within(maxClaims, 1, 30)
                || !within(maxMutations, 1, 200) || !within(maxSwitches, 1, 100)
                || !within(maxResets, 0, 10)) {
            throw new IllegalStateException("Configuración de la demo inválida");
        }
    }

    private static boolean within(Duration value, long min, long max) {
        return value != null && value.compareTo(Duration.ofSeconds(min)) >= 0
                && value.compareTo(Duration.ofSeconds(max)) <= 0;
    }

    private static boolean within(int value, int min, int max) {
        return value >= min && value <= max;
    }
}
