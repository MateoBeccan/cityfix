package com.backend.cityfix;

import com.backend.cityfix.security.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(locations = "classpath:application-test.properties")
@AutoConfigureMockMvc
class SecurityAndIntegrityTests {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Autowired DataSource dataSource;
    @Autowired JwtService jwt;
    @Autowired PasswordEncoder passwords;
    @Value("${jwt.secret}") String secret;
    @Value("${jwt.issuer}") String issuer;
    @Value("${jwt.audience}") String audience;

    @Test
    void rejectsDemoBearerAndKeepsConventionalModeIndependent() throws Exception {
        String practiceToken = Jwts.builder().issuer("cityfix-demo").audience().add("cityfix-demo-api").and()
                .subject(UUID.randomUUID().toString()).id(UUID.randomUUID().toString())
                .expiration(Date.from(Instant.now().plusSeconds(60)))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8))).compact();
        mvc.perform(get("/api/users/me").header("Authorization", "Bearer " + practiceToken))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/demo/config")).andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));
        long citizen = account("CIUDADANO");
        mvc.perform(get("/api/demo/workspace").header("Authorization", "Bearer " + jwt.generateToken(citizen)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/claims/feed")).andExpect(status().isOk());
    }

    @Test
    void commitsExactlyOneHistoryAndNotificationAndTreatsSameStateAsNoOp() throws Exception {
        long owner = account("CIUDADANO");
        long claim = claim(owner);
        long operator = account("OPERADOR");

        mvc.perform(transition(claim, operator, "En Proceso", 0))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        assertClaim(claim, "En Proceso", 1, 1);

        mvc.perform(transition(claim, operator, "en proceso", 1))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        assertClaim(claim, "En Proceso", 1, 1);

        mvc.perform(transition(claim, operator, "En Proceso", 0))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CLAIM_VERSION_CONFLICT"));
        assertClaim(claim, "En Proceso", 1, 1);
    }

    @ParameterizedTest
    @CsvSource({
            "reclamos, id_reclamo, version = 0",
            "claim_history, claim_id, FALSE",
            "notification, reclamo_id, FALSE"
    })
    void rollsBackEverythingWhenDatabaseRejectsAnyWrite(String table, String claimColumn, String rejectedRowCheck)
            throws Exception {
        long claim = claim(account("CIUDADANO"));
        long operator = account("OPERADOR");
        String constraint = "test_stage2_" + claim;
        // The constraint affects only this test's own fixture in the dedicated PostgreSQL database.
        jdbc.execute("ALTER TABLE %s ADD CONSTRAINT %s CHECK (%s <> %d OR %s)"
                .formatted(table, constraint, claimColumn, claim, rejectedRowCheck));
        try {
            mvc.perform(transition(claim, operator, "En Proceso", 0))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("CONFLICT"))
                    .andExpect(content().string(not(containsString(constraint))));
            assertClaim(claim, "Pendiente", 0, 0);
        } finally {
            jdbc.execute("ALTER TABLE %s DROP CONSTRAINT %s".formatted(table, constraint));
        }
    }

    @Test
    void rollsBackOnUnexpectedDatabaseFailureAndReturnsSafe500() throws Exception {
        long claim = claim(account("CIUDADANO"));
        long operator = account("OPERADOR");
        String function = "test_stage2_raise_" + claim;
        jdbc.execute("""
                CREATE FUNCTION %s() RETURNS trigger LANGUAGE plpgsql AS $failure$
                BEGIN
                    RAISE EXCEPTION 'internal_connection_detail' USING ERRCODE = 'XX000';
                END
                $failure$
                """.formatted(function));
        try {
            jdbc.execute("""
                    CREATE TRIGGER %s BEFORE INSERT ON notification FOR EACH ROW
                    WHEN (NEW.reclamo_id = %d) EXECUTE FUNCTION %s()
                    """.formatted(function, claim, function));
            mvc.perform(transition(claim, operator, "En Proceso", 0))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                    .andExpect(content().string(not(containsString("internal_connection_detail"))))
                    .andExpect(jsonPath("$.trace").doesNotExist());
            assertClaim(claim, "Pendiente", 0, 0);
        } finally {
            jdbc.execute("DROP TRIGGER IF EXISTS " + function + " ON notification");
            jdbc.execute("DROP FUNCTION " + function + "()");
        }
    }

    @Test
    void concurrentRequestsThatReadVersionZeroCommitOnlyOneTransition() throws Exception {
        long claim = claim(account("CIUDADANO"));
        long operator = account("OPERADOR");
        try (var gate = dataSource.getConnection(); var workers = Executors.newFixedThreadPool(2)) {
            gate.setAutoCommit(false);
            try (var statement = gate.prepareStatement("SELECT id_reclamo FROM reclamos WHERE id_reclamo = ? FOR UPDATE")) {
                statement.setLong(1, claim);
                statement.executeQuery().close();
            }
            try {
                var first = workers.submit(() -> mvc.perform(transition(claim, operator, "En Proceso", 0)).andReturn());
                var second = workers.submit(() -> mvc.perform(transition(claim, operator, "Resuelto", 0)).andReturn());

                long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
                // Both calls must reach the UPDATE with the same original version while the row is locked.
                int blocked = 0;
                while (System.nanoTime() < deadline) {
                    blocked = jdbc.queryForObject("""
                            SELECT count(*) FROM pg_stat_activity
                            WHERE datname = current_database() AND wait_event_type = 'Lock'
                              AND query LIKE 'update reclamos set %'
                            """, Integer.class);
                    if (blocked == 2) break;
                    Thread.sleep(25);
                }
                gate.commit();
                assertThat(blocked).isEqualTo(2);

                List<MvcResult> results = List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS));
                assertThat(results).extracting(result -> result.getResponse().getStatus()).containsExactlyInAnyOrder(200, 409);
                var committed = results.stream().filter(result -> result.getResponse().getStatus() == 200).findFirst().orElseThrow();
                var conflict = results.stream().filter(result -> result.getResponse().getStatus() == 409).findFirst().orElseThrow();
                String newStatus = json.readTree(committed.getResponse().getContentAsByteArray()).at("/estado/nombre").asText();
                assertThat(json.readTree(conflict.getResponse().getContentAsByteArray()).get("code").asText())
                        .isEqualTo("CLAIM_VERSION_CONFLICT");
                assertClaim(claim, newStatus, 1, 1);
                assertThat(jdbc.queryForObject("""
                        SELECT s.nombre FROM claim_history h JOIN estados s ON h.status_id = s.id_estado
                        WHERE h.claim_id = ?
                        """, String.class, claim)).isEqualTo(newStatus);
                assertThat(jdbc.queryForObject("SELECT mensaje FROM notification WHERE reclamo_id = ?", String.class, claim))
                        .endsWith(newStatus);
            } finally {
                gate.rollback();
            }
        }
    }

    @Test
    void verifiesTokenAndResolvesCurrentIdentityAndRoles() throws Exception {
        long id = account("ADMIN");
        String valid = authorization(id);
        mvc.perform(get("/api/users/me").header("Authorization", valid))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.role.nombre").value("ADMIN"));
        mvc.perform(get("/api/roles").header("Authorization", valid)).andExpect(status().isOk());

        for (String invalid : List.of(
                "Bearer invalid",
                signed(id, issuer, audience, Instant.now().minusSeconds(10), new byte[32]),
                signed(id, issuer, audience, Instant.now().plusSeconds(120), new byte[32]),
                signed(id, "another-issuer", audience, Instant.now().plusSeconds(120), secret.getBytes(StandardCharsets.UTF_8)),
                signed(id, issuer, "another-audience", Instant.now().plusSeconds(120), secret.getBytes(StandardCharsets.UTF_8)),
                signed(id, issuer, audience, Instant.now().minusSeconds(10), secret.getBytes(StandardCharsets.UTF_8)))) {
            mvc.perform(get("/api/users/me").header("Authorization", invalid))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string("WWW-Authenticate", "Bearer"))
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                    .andExpect(jsonPath("$.trace").doesNotExist());
        }
        jdbc.update("""
                UPDATE usuarios SET id_rol = (SELECT id_rol FROM roles WHERE nombre = 'CIUDADANO'), email = ?
                WHERE id_usuario = ?
                """, UUID.randomUUID() + "@example.com", id);
        mvc.perform(get("/api/roles").header("Authorization", valid))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(get("/api/users/me").header("Authorization", valid))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.role.nombre").value("CIUDADANO"));
        jdbc.update("DELETE FROM usuarios WHERE id_usuario = ?", id);
        mvc.perform(get("/api/users/me").header("Authorization", valid)).andExpect(status().isUnauthorized());
    }

    @Test
    void enforcesRolesOwnershipAndWriteContracts() throws Exception {
        long owner = account("CIUDADANO");
        long citizen = account("CIUDADANO");
        long operator = account("OPERADOR");
        long admin = account("ADMIN");
        long claim = claim(owner);
        mvc.perform(get("/api/claims/{id}", claim))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        mvc.perform(get("/api/claims/{id}", claim).header("Authorization", authorization(citizen)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/claims/{id}", claim).header("Authorization", authorization(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.usuario.email").doesNotExist());
        mvc.perform(get("/api/claims/{id}", claim).header("Authorization", authorization(operator)))
                .andExpect(status().isOk());
        mvc.perform(transition(claim, citizen, "En Proceso", 0)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/claims/admin/{id}", claim).param("version", "0").header("Authorization", authorization(operator)))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/claims/{id}", claim).param("version", "0").header("Authorization", authorization(citizen)))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/claims/{id}", claim).header("Authorization", authorization(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"titulo":"Luminaria dañada","descripcion":"Detalle nuevo sobre el problema","version":0}
                                """))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/users/update-profile").header("Authorization", authorization(citizen))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Cuenta Prueba","email":"prueba@example.com","roleId":"ADMIN"}
                                """))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        Map<String, Object> categoryWithId = Map.of("id", 1, "nombre", "Categoría de prueba");
        mvc.perform(post("/api/categories").header("Authorization", authorization(operator))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"Nueva categoría\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/categories").header("Authorization", authorization(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(categoryWithId)))
                .andExpect(status().isBadRequest());
        mvc.perform(transition(claim, operator, "En Proceso", 0)).andExpect(status().isOk());
        long notification = jdbc.queryForObject("SELECT id FROM notification WHERE reclamo_id = ?", Long.class, claim);
        mvc.perform(get("/api/notifications/{id}", notification).header("Authorization", authorization(operator)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/notifications/{id}", notification).header("Authorization", authorization(owner)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.usuario").doesNotExist());
        mvc.perform(post("/api/notifications/clear").header("Authorization", authorization(owner)))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification WHERE id = ?", Long.class, notification)).isZero();
    }

    @Test
    void bothAdminCreationRoutesHashPasswordsAndReturnSafeDtos() throws Exception {
        long admin = account("ADMIN");
        Long role = jdbc.queryForObject("SELECT id_rol FROM roles WHERE nombre = 'OPERADOR'", Long.class);
        for (boolean explicitRole : List.of(true, false)) {
            String email = UUID.randomUUID() + "@example.com";
            String route = explicitRole ? "/api/users/create-with-role" : "/api/users";
            Object roleValue = explicitRole ? "OPERADOR" : Map.of("id", role);
            mvc.perform(post(route).header("Authorization", authorization(admin))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsString(Map.of("nombre", "Cuenta de prueba", "email", email,
                                    "password", "Contrasena2026", explicitRole ? "roleName" : "role", roleValue))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.role.nombre").value("OPERADOR"))
                    .andExpect(jsonPath("$.password").doesNotExist());
            String stored = jdbc.queryForObject("SELECT password FROM usuarios WHERE email = ?", String.class, email);
            assertThat(passwords.matches("Contrasena2026", stored)).isTrue();
        }
    }

    @Test
    void enforcesCorsPaginationAndLimitsIgnoringForwardedFor() throws Exception {
        mvc.perform(options("/api/claims/feed").header("Origin", "https://frontend.cityfix.test")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "Authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://frontend.cityfix.test"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
        for (String origin : List.of("https://unknown.example", "http://localhost:5173")) {
            mvc.perform(options("/api/claims/feed").header("Origin", origin)
                            .header("Access-Control-Request-Method", "GET"))
                    .andExpect(status().isForbidden()).andExpect(header().doesNotExist("Access-Control-Allow-Origin"))
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
        mvc.perform(get("/api/claims/feed").param("size", "101")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/claims/feed").param("page", "-1")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/notifications/paged").param("size", "0")
                        .header("Authorization", authorization(account("CIUDADANO"))))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(" ".repeat(16385)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        // Use a single socket address and distinct forwarded headers throughout the fixed window.
        for (int index = 0; index < 21; index++) {
            int expected = index < 20 ? 400 : 429;
            var result = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}")
                            .header("X-Forwarded-For", "198.51.100." + (index + 1))
                            .with(request -> { request.setRemoteAddr("192.0.2.24"); return request; }))
                    .andExpect(status().is(expected));
            if (expected == 429) {
                result.andExpect(header().exists("Retry-After")).andExpect(jsonPath("$.code").value("RATE_LIMITED"));
            }
        }
    }

    private String signed(long id, String tokenIssuer, String tokenAudience, Instant expiry, byte[] key) {
        return "Bearer " + Jwts.builder().subject(Long.toString(id)).issuer(tokenIssuer)
                .audience().add(tokenAudience).and().expiration(Date.from(expiry))
                .signWith(Keys.hmacShaKeyFor(key)).compact();
    }

    private String authorization(long id) {
        return "Bearer " + jwt.generateToken(id);
    }

    private long account(String role) {
        return jdbc.queryForObject("""
                INSERT INTO usuarios (nombre, email, password, id_rol)
                SELECT 'Cuenta de prueba', ?, ?, id_rol FROM roles WHERE nombre = ? RETURNING id_usuario
                """, Long.class, UUID.randomUUID() + "@example.com", passwords.encode("Ciudad2026"), role);
    }

    private long claim(long owner) {
        return jdbc.queryForObject("""
                INSERT INTO reclamos (titulo, descripcion, fecha_creacion, id_usuario, id_categoria, id_estado)
                SELECT 'Luminaria de prueba', 'Descripción de prueba', CURRENT_TIMESTAMP, ?,
                    (SELECT min(id_categoria) FROM categorias), id_estado
                FROM estados WHERE nombre = 'Pendiente' RETURNING id_reclamo
                """, Long.class, owner);
    }

    private MockHttpServletRequestBuilder transition(long claim, long user, String state, long version) throws Exception {
        return put("/api/claims/{id}/status", claim).header("Authorization", authorization(user))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("estadoNombre", state, "version", version)));
    }

    private void assertClaim(long claim, String status, long version, long changes) {
        assertThat(jdbc.queryForObject("""
                SELECT s.nombre FROM reclamos r JOIN estados s ON r.id_estado = s.id_estado WHERE r.id_reclamo = ?
                """, String.class, claim)).isEqualTo(status);
        assertThat(jdbc.queryForObject("SELECT version FROM reclamos WHERE id_reclamo = ?", Long.class, claim))
                .isEqualTo(version);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM claim_history WHERE claim_id = ?", Long.class, claim))
                .isEqualTo(changes);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM notification WHERE reclamo_id = ?", Long.class, claim))
                .isEqualTo(changes);
    }
}
