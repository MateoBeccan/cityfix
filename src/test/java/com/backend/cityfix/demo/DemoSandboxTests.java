package com.backend.cityfix.demo;

import com.backend.cityfix.security.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

@SpringBootTest(properties = {
        "spring.datasource.url=${CITYFIX_DEMO_TEST_DATABASE_URL}",
        "spring.datasource.username=${CITYFIX_DEMO_TEST_DATABASE_USERNAME}",
        "spring.datasource.password=${CITYFIX_DEMO_TEST_DATABASE_PASSWORD}",
        "cityfix.demo.enabled=true",
        "cityfix.demo.secret=${CITYFIX_DEMO_TEST_JWT_SECRET}",
        "cityfix.demo.cleanup-interval=10m"
})
@ActiveProfiles("demo")
@AutoConfigureMockMvc
class DemoSandboxTests {
    private static final AtomicInteger CLIENTS = new AtomicInteger(1);
    private final String address = "192.0.2." + CLIENTS.getAndIncrement();
    private final java.util.Set<UUID> createdSessions = ConcurrentHashMap.newKeySet();

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate db;
    @Autowired DemoTokens tokens;
    @Autowired DemoSessions sessions;
    @Value("${CITYFIX_TEST_JWT_SECRET}") String conventionalSecret;

    @AfterEach
    void removeOwnFixtures() {
        for (UUID id : createdSessions) {
            db.update("DELETE FROM cityfix_demo.sessions WHERE id = ?", id);
        }
    }

    @Test
    void twoSessionsIsolateClaimsCommentsReactionsHistoryAndNotifications() throws Exception {
        String community = response(get("/api/demo/community"), null, 200).getResponse().getContentAsString();
        String citizen = start("CIUDADANO");
        String other = start("CIUDADANO");
        UUID claim = id(create(citizen));
        assertThat(workspace(citizen).get("claims").size()).isEqualTo(7);
        assertThat(workspace(other).get("claims").size()).isEqualTo(6);

        JsonNode otherBefore = workspace(other);
        String path = "/api/demo/claims/" + claim;
        response(get(path), other, 404);
        response(body(put(path), Map.of("version", 0, "template", "BACHE", "location", "SUR")), other, 404);
        response(body(post(path + "/comments"), Map.of("preset", "CONFIRMO")), other, 404);
        response(body(put(path + "/reaction"), Map.of("active", true)), other, 404);
        assertThat(workspace(other)).isEqualTo(otherBefore);
        assertThat(count("comments", claim)).isZero();
        assertThat(count("reactions", claim)).isZero();

        response(body(post(path + "/comments"), Map.of("preset", "CONFIRMO")), citizen, 204);
        response(body(put(path + "/reaction"), Map.of("active", true)), citizen, 204);
        response(body(put(path + "/reaction"), Map.of("active", true)), citizen, 204);
        JsonNode edit = data(body(put(path), Map.of("version", 0, "template", "SUMIDERO", "location", "OESTE")), citizen, 200);
        assertThat(edit.get("version").asLong()).isEqualTo(1);
        UUID neighbor = id(workspace(citizen).get("claims").valueStream()
                .filter(item -> item.get("authorId").asInt() == 4).findFirst().orElseThrow());
        response(body(put("/api/demo/claims/" + neighbor),
                Map.of("version", 0, "template", "BACHE", "location", "SUR")), citizen, 404);

        response(transition(path, "RESUELTO", 1), citizen, 403);
        String operator = perspective(citizen, "OPERADOR");
        response(get("/api/demo/workspace"), citizen, 401);
        String otherOperator = perspective(other, "OPERADOR");
        response(transition(path, "RESUELTO", 1), otherOperator, 404);
        assertThat(count("history", claim)).isZero();
        assertThat(count("notifications", claim)).isZero();

        data(transition(path, "RESUELTO", 1), operator, 200);
        data(transition(path, "RESUELTO", 2), operator, 200);
        assertThat(data(get("/api/demo/claims").param("category", "OTROS").param("status", "RESUELTO"),
                operator, 200).get(0).get("id").asText()).isEqualTo(claim.toString());
        assertThat(workspace(operator).get("notifications").size()).isZero();
        String currentCitizen = perspective(operator, "CIUDADANO");
        String otherCitizen = perspective(otherOperator, "CIUDADANO");
        JsonNode detail = data(get(path), currentCitizen, 200);
        assertThat(detail.get("comments").size()).isOne();
        assertThat(detail.get("history").size()).isOne();
        assertThat(detail.at("/claim/reactions").asInt()).isOne();
        assertThat(detail.at("/claim/status").asText()).isEqualTo("RESUELTO");
        long notification = workspace(currentCitizen).get("notifications").get(0).get("id").asLong();
        String notificationPath = "/api/demo/notifications/" + notification + "/read";
        response(put(notificationPath), otherCitizen, 404);
        assertThat(db.queryForObject("SELECT is_read FROM cityfix_demo.notifications WHERE id = ?",
                Boolean.class, notification)).isFalse();
        response(put(notificationPath), currentCitizen, 204);
        assertThat(workspace(currentCitizen).get("notifications").get(0).get("read").asBoolean()).isTrue();
        JsonNode otherAfter = workspace(otherCitizen);
        for (String field : List.of("claims", "notifications", "categories")) {
            assertThat(otherAfter.get(field)).isEqualTo(otherBefore.get(field));
        }
        assertThat(otherAfter.at("/quotas/switches").asInt()).isEqualTo(28);
        assertThat(otherAfter.at("/quotas/mutations").asInt()).isEqualTo(60);

        String foreignAdmin = perspective(otherCitizen, "ADMIN");
        response(delete(path).param("version", "2"), foreignAdmin, 404);
        assertThat(count("history", claim)).isOne();
        assertThat(count("notifications", claim)).isOne();
        assertThat(response(get("/api/demo/community"), null, 200).getResponse().getContentAsString()).isEqualTo(community);
        assertThat(db.queryForObject("SELECT count(*) FROM public.reclamos", Integer.class)).isZero();
        assertThat(db.queryForObject("SELECT count(*) FROM public.comentarios", Integer.class)).isZero();
    }

    @Test
    void catalogsAndUsersStayInScopeAndResetIsIndependent() throws Exception {
        String administrator = start("ADMIN");
        String other = start("ADMIN");
        assertThat(workspace(administrator).get("users").size()).isEqualTo(4);
        assertThat(workspace(other).get("users").size()).isEqualTo(4);
        assertThat(db.queryForObject("SELECT count(*) FROM cityfix_demo.actors WHERE session_id = ?",
                Integer.class, sessionId(administrator))).isEqualTo(4);
        assertThat(db.queryForObject("SELECT count(*) FROM public.usuarios", Integer.class)).isZero();
        String category = "/api/demo/categories/OTROS";
        response(body(put(category), Map.of("enabled", false)), administrator, 204);
        assertThat(categoryEnabled(administrator)).isFalse();
        assertThat(categoryEnabled(other)).isTrue();
        UUID obsolete = id(workspace(administrator).get("claims").get(0));
        UUID independent = id(workspace(other).get("claims").get(0));
        String citizen = perspective(administrator, "CIUDADANO");
        assertThat(workspace(citizen).get("users").isEmpty()).isTrue();
        response(body(post("/api/demo/claims"), Map.of("template", "SUMIDERO", "location", "SUR")), citizen, 400);
        assertThat(workspace(citizen).at("/quotas/claims").asInt()).isEqualTo(10);
        assertThat(workspace(citizen).at("/quotas/mutations").asInt()).isEqualTo(59);
        create(citizen);
        String reset = token(data(post("/api/demo/session/reset"), citizen, 200));
        response(get("/api/demo/workspace"), citizen, 401);
        response(get("/api/demo/claims/" + obsolete), reset, 404);
        response(get("/api/demo/claims/" + independent), other, 200);
        assertThat(workspace(reset).get("claims").size()).isEqualTo(6);
        assertThat(workspace(reset).get("notifications").size()).isEqualTo(2);
        assertThat(workspace(reset).at("/quotas/claims").asInt()).isEqualTo(9);
        assertThat(workspace(reset).at("/quotas/resets").asInt()).isEqualTo(2);
        assertThat(categoryEnabled(reset)).isTrue();
        String localAdmin = perspective(reset, "ADMIN");
        JsonNode target = workspace(localAdmin).get("claims").get(0);
        response(delete("/api/demo/claims/" + id(target)).param("version", "0"), localAdmin, 204);
        assertThat(workspace(localAdmin).get("claims").size()).isEqualTo(5);
        assertThat(workspace(other).get("claims").size()).isEqualTo(6);
    }

    @Test
    void separatesTokenTypesAndRejectsMalformedExpiredRevokedAndClosedSessions() throws Exception {
        String admin = start("ADMIN");
        response(get("/api/users"), admin, 403);
        response(get("/api/roles"), admin, 403);
        response(post("/api/auth/register"), admin, 403);
        response(post("/api/auth/login"), null, 401);
        response(get("/api/demo/workspace"), null, 401);
        String conventional = new JwtService(conventionalSecret, "cityfix", "cityfix-api", 60000).generateToken(1L);
        response(get("/api/demo/workspace"), conventional, 401);
        response(body(post("/api/demo/sessions"), Map.of("perspective", "ADMIN")), conventional, 401);
        String[] parts = admin.split("\\.");
        parts[2] = (parts[2].startsWith("A") ? "B" : "A") + parts[2].substring(1);
        response(get("/api/demo/workspace"), String.join(".", parts), 401);
        DemoTokens.Principal claims = tokens.authenticate(admin);
        Instant now = Instant.now();
        String expired = tokens.issue(claims.id(), claims.generation(), now.minusSeconds(30), now.minusSeconds(10));
        response(get("/api/demo/workspace"), expired, 401);
        String renewed = token(data(post("/api/demo/session/refresh"), admin, 200));
        assertThat(renewed).isNotEqualTo(admin);
        response(get("/api/demo/claims"), admin, 401);
        response(delete("/api/demo/session"), renewed, 204);
        assertThat(tokens.authenticate(renewed).tokenExpiresAt()).isAfter(Instant.now());
        response(get("/api/demo/workspace"), renewed, 401);
        response(post("/api/demo/session/reset"), renewed, 401);
    }

    @Test
    void rejectsUncontrolledInputWithoutWriting() throws Exception {
        String citizen = start("CIUDADANO");
        JsonNode baseline = workspace(citizen);
        response(body(post("/api/demo/claims"), Map.of("template", "BACHE", "location", "Dirección libre")), citizen, 400);
        response(body(post("/api/demo/claims"), Map.of("template", "BACHE", "location", "SUR",
                "imagenUrl", "https://example.invalid/photo")), citizen, 400);
        response(body(post("/api/demo/claims"), Map.of("template", 0, "location", "SUR")), citizen, 400);
        response(body(put("/api/demo/session/perspective"), Map.of("perspective", "ADMIN", "sessionId", UUID.randomUUID())), citizen, 400);
        assertThat(workspace(citizen)).isEqualTo(baseline);
    }

    @Test
    void foreignKeysRejectCrossSessionChildrenAndExpiryPurgesOnlyInactiveData() throws Exception {
        String owner = start("CIUDADANO");
        String active = start("CIUDADANO");
        UUID ownerId = sessionId(owner);
        UUID activeId = sessionId(active);
        UUID claim = id(create(owner));
        assertThatThrownBy(() -> db.update("""
                INSERT INTO cityfix_demo.comments (session_id, claim_id, actor_id, preset)
                VALUES (?, ?, 1, 'CONFIRMO')
                """, activeId, claim)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> db.update("INSERT INTO cityfix_demo.reactions VALUES (?, ?, 1)", activeId, claim))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> db.update("""
                INSERT INTO cityfix_demo.notifications (session_id, claim_id, recipient_id, status)
                VALUES (?, ?, 1, 'RESUELTO')
                """, activeId, claim)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> db.update("""
                INSERT INTO cityfix_demo.history (session_id, claim_id, actor_id, previous_status, status, observation)
                VALUES (?, ?, 2, 'PENDIENTE', 'RESUELTO', 'REVISION')
                """, activeId, claim)).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(count("comments", claim)).isZero();
        assertThat(count("reactions", claim)).isZero();
        assertThat(count("history", claim)).isZero();
        assertThat(count("notifications", claim)).isZero();
        db.update("""
                UPDATE cityfix_demo.sessions SET created_at = clock_timestamp() - interval '2 minutes',
                expires_at = clock_timestamp() - interval '1 minute' WHERE id = ?
                """, ownerId);
        response(get("/api/demo/workspace"), owner, 401);
        response(post("/api/demo/session/refresh"), owner, 401);
        assertThat(tokens.authenticate(owner).tokenExpiresAt()).isAfter(Instant.now());
        assertThat(sessions.cleanup()).isGreaterThanOrEqualTo(1);
        assertThat(db.queryForObject("SELECT count(*) FROM cityfix_demo.claims WHERE session_id = ?",
                Integer.class, ownerId)).isZero();
        assertThat(workspace(active).get("claims").size()).isEqualTo(6);
    }

    @Test
    void concurrentAdmissionAndClaimCreationCannotExceedQuotas() throws Exception {
        List<MvcResult> admissions = race(8, () -> call(body(post("/api/demo/sessions"),
                Map.of("perspective", "CIUDADANO")), null));
        List<String> tickets = new ArrayList<>();
        for (MvcResult result : admissions) {
            if (result.getResponse().getStatus() == 201) {
                tickets.add(token(json.readTree(result.getResponse().getContentAsString())));
            } else {
                assertRateLimited(result);
            }
        }
        assertThat(tickets).hasSize(5);
        String citizen = tickets.getFirst();
        List<MvcResult> writes = race(14, () -> call(body(post("/api/demo/claims"),
                Map.of("template", "LUMINARIA", "location", "NORTE")), citizen));
        assertThat(writes.stream().filter(result -> result.getResponse().getStatus() == 201).count()).isEqualTo(10);
        writes.stream().filter(result -> result.getResponse().getStatus() != 201).forEach(this::assertRateLimited);
        assertThat(workspace(citizen).get("claims").size()).isEqualTo(16);
        assertThat(workspace(citizen).at("/quotas/claims").asInt()).isZero();
        assertThat(db.queryForObject("SELECT claims_created FROM cityfix_demo.sessions WHERE id = ?",
                Integer.class, sessionId(citizen))).isEqualTo(10);
    }

    @Test
    void concurrentTransitionsCommitOnceAndDatabaseFailureRollsBackAllWrites() throws Exception {
        String citizen = start("CIUDADANO");
        UUID claim = id(create(citizen));
        String operator = perspective(citizen, "OPERADOR");
        String path = "/api/demo/claims/" + claim;
        int mutations = workspace(operator).at("/quotas/mutations").asInt();
        db.execute("""
                ALTER TABLE cityfix_demo.notifications ADD CONSTRAINT demo_test_reject_notification
                CHECK (claim_id <> '%s'::uuid)
                """.formatted(claim));
        try {
            response(transition(path, "RESUELTO", 0), operator, 409);
        } finally {
            db.execute("ALTER TABLE cityfix_demo.notifications DROP CONSTRAINT demo_test_reject_notification");
        }
        assertThat(workspace(operator).at("/quotas/mutations").asInt()).isEqualTo(mutations);
        assertThat(data(get(path), operator, 200).at("/claim/version").asLong()).isZero();
        assertThat(count("history", claim)).isZero();
        assertThat(count("notifications", claim)).isZero();

        var results = race(2, () -> call(transition(path, "EN_PROCESO", 0), operator));
        assertThat(results.stream().map(result -> result.getResponse().getStatus())).containsExactlyInAnyOrder(200, 409);
        assertThat(data(get(path), operator, 200).at("/claim/version").asLong()).isOne();
        assertThat(count("history", claim)).isOne();
        assertThat(count("notifications", claim)).isOne();
    }

    @Test
    void switchAndResetBudgetsRemainCappedForTheLifetimeOfTheSession() throws Exception {
        String bearer = start("CIUDADANO");
        for (int index = 0; index < 3; index++) {
            bearer = token(data(post("/api/demo/session/reset"), bearer, 200));
        }
        assertRateLimited(response(post("/api/demo/session/reset"), bearer, 429));
        for (int index = 0; index < 30; index++) {
            bearer = perspective(bearer, index % 2 == 0 ? "OPERADOR" : "CIUDADANO");
        }
        assertRateLimited(response(body(put("/api/demo/session/perspective"), Map.of("perspective", "ADMIN")), bearer, 429));
        assertThat(workspace(bearer).at("/quotas/switches").asInt()).isZero();
        assertThat(workspace(bearer).at("/quotas/resets").asInt()).isZero();
        assertThat(db.queryForObject("SELECT perspective FROM cityfix_demo.sessions WHERE id = ?",
                String.class, sessionId(bearer))).isEqualTo("CIUDADANO");
    }

    @Test
    void participationWritesShareAMutationBudget() throws Exception {
        String bearer = start("CIUDADANO");
        UUID claim = id(create(bearer));
        String path = "/api/demo/claims/" + claim;
        for (int index = 0; index < 59; index++) {
            response(body(post(path + "/comments"), Map.of("preset", "GRACIAS")), bearer, 204);
        }
        assertRateLimited(response(body(put(path + "/reaction"), Map.of("active", true)), bearer, 429));
        assertThat(count("comments", claim)).isEqualTo(59);
        assertThat(count("reactions", claim)).isZero();
        assertThat(workspace(bearer).at("/quotas/mutations").asInt()).isZero();
    }

    private JsonNode workspace(String token) throws Exception {
        return data(get("/api/demo/workspace"), token, 200);
    }

    private String start(String perspective) throws Exception {
        return token(data(body(post("/api/demo/sessions"), Map.of("perspective", perspective)), null, 201));
    }

    private String perspective(String token, String next) throws Exception {
        return token(data(body(put("/api/demo/session/perspective"), Map.of("perspective", next)), token, 200));
    }

    private JsonNode create(String token) throws Exception {
        return data(body(post("/api/demo/claims"), Map.of("template", "LUMINARIA", "location", "SUR")), token, 201);
    }

    private MockHttpServletRequestBuilder transition(String path, String status, long version) throws Exception {
        return body(put(path + "/status"), Map.of("version", version, "status", status, "observation", "REVISION"));
    }

    private UUID id(JsonNode claim) {
        return UUID.fromString(claim.get("id").asText());
    }

    private String token(JsonNode ticket) {
        String bearer = ticket.get("token").asText();
        createdSessions.add(sessionId(bearer));
        return bearer;
    }

    private UUID sessionId(String token) {
        return tokens.authenticate(token).id();
    }

    private boolean categoryEnabled(String token) {
        return db.queryForObject("SELECT enabled FROM cityfix_demo.categories WHERE session_id = ? AND id = 'OTROS'",
                Boolean.class, sessionId(token));
    }

    private int count(String table, UUID claim) {
        return db.queryForObject("SELECT count(*) FROM cityfix_demo." + table + " WHERE claim_id = ?", Integer.class, claim);
    }

    private MockHttpServletRequestBuilder body(MockHttpServletRequestBuilder request, Object data) throws Exception {
        return request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(data));
    }

    private JsonNode data(MockHttpServletRequestBuilder request, String token, int status) throws Exception {
        MvcResult result = response(request, token, status);
        return json.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private MvcResult response(MockHttpServletRequestBuilder request, String token, int status) throws Exception {
        MvcResult result = call(request, token);
        assertThat(result.getResponse().getStatus()).as(result.getRequest().getMethod() + " " + result.getRequest().getRequestURI()
                + " " + result.getResponse().getContentAsString()).isEqualTo(status);
        assertThat(result.getResponse().getHeader("Cache-Control")).contains("no-store");
        return result;
    }

    private MvcResult call(MockHttpServletRequestBuilder request, String token) throws Exception {
        if (token != null) request.header("Authorization", "Bearer " + token);
        return mvc.perform(request.with(servlet -> {
            servlet.setRemoteAddr(address);
            return servlet;
        })).andReturn();
    }

    private void assertRateLimited(MvcResult result) {
        assertThat(result.getResponse().getStatus()).isEqualTo(429);
        assertThat(Long.parseLong(result.getResponse().getHeader("Retry-After"))).isPositive();
    }

    private List<MvcResult> race(int count, Callable<MvcResult> operation) throws Exception {
        var ready = new CountDownLatch(count);
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(count)) {
            var work = new ArrayList<java.util.concurrent.Future<MvcResult>>();
            for (int index = 0; index < count; index++) {
                work.add(pool.submit(() -> {
                    ready.countDown();
                    if (!start.await(10, TimeUnit.SECONDS)) throw new IllegalStateException("Los actores no iniciaron");
                    return operation.call();
                }));
            }
            boolean simultaneous = ready.await(10, TimeUnit.SECONDS);
            start.countDown();
            assertThat(simultaneous).isTrue();
            List<MvcResult> results = new ArrayList<>();
            for (var item : work) results.add(item.get(20, TimeUnit.SECONDS));
            return results;
        }
    }
}
