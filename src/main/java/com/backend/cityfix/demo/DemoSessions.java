package com.backend.cityfix.demo;

import com.backend.cityfix.config.ApiError;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static com.backend.cityfix.demo.DemoScenario.Perspective;

@Service
@Profile("demo")
@DependsOnDatabaseInitialization
class DemoSessions {
    private static final int CLEANUP_BATCH = 20;
    private final JdbcTemplate db;
    private final DemoSettings settings;
    private final DemoStore store;
    private final DemoTokens tokens;

    DemoSessions(JdbcTemplate db, DemoSettings settings, DemoStore store, DemoTokens tokens) {
        this.db = db;
        this.settings = settings;
        this.store = store;
        this.tokens = tokens;
        DemoConfiguration.verifyDatabase(db);
        db.queryForObject("SELECT singleton FROM cityfix_demo.admission WHERE singleton", Boolean.class);
    }

    @Transactional
    public Ticket start(Perspective perspective) {
        if (!settings.creationEnabled()) {
            throw new DemoFailure(ApiError.DEMO_UNAVAILABLE);
        }
        db.queryForObject("SELECT singleton FROM cityfix_demo.admission WHERE singleton FOR UPDATE", Boolean.class);
        cleanup();
        Instant now = databaseTime();
        var capacity = db.queryForObject("""
                SELECT count(*), min(expires_at) AS earliest_expiry FROM cityfix_demo.sessions
                WHERE closed_at IS NULL AND expires_at > ?
                """, (row, index) -> new Capacity(row.getInt(1), instant(row, "earliest_expiry")), timestamp(now));
        if (capacity.active() >= settings.maxActiveSessions()) {
            throw limited(now, capacity.earliestExpiry());
        }

        UUID id = UUID.randomUUID();
        Instant expiresAt = now.plus(settings.sessionTtl());
        UUID generation = UUID.randomUUID();
        db.update("""
                INSERT INTO cityfix_demo.sessions (id, created_at, expires_at, perspective, generation)
                VALUES (?, ?, ?, ?, ?)
                """, id, timestamp(now), timestamp(expiresAt), perspective.name(), generation);
        store.seed(id);
        return ticket(id, generation, perspective, now, expiresAt);
    }

    @Transactional
    public Ticket switchPerspective(DemoTokens.Principal principal, Perspective perspective) {
        Session session = lock(principal);
        if (session.perspective() == perspective) {
            return ticket(session.id(), session.generation(), perspective, session.now(), session.expiresAt());
        }
        if (session.switches() >= settings.maxSwitches()) {
            throw limited(session.now(), session.expiresAt());
        }
        UUID generation = UUID.randomUUID();
        db.update("""
                UPDATE cityfix_demo.sessions SET perspective = ?, generation = ?, switches = switches + 1
                WHERE id = ?
                """, perspective.name(), generation, session.id());
        return ticket(session.id(), generation, perspective, session.now(), session.expiresAt());
    }

    @Transactional
    public Ticket refresh(DemoTokens.Principal principal) {
        Session session = lock(principal);
        // Rotation on refresh invalidates the old bearer, including concurrent refreshes.
        UUID generation = UUID.randomUUID();
        db.update("UPDATE cityfix_demo.sessions SET generation = ? WHERE id = ?", generation, session.id());
        return ticket(session.id(), generation, session.perspective(), session.now(), session.expiresAt());
    }

    @Transactional
    public Ticket reset(DemoTokens.Principal principal) {
        Session session = lock(principal);
        if (session.resets() >= settings.maxResets()) {
            throw limited(session.now(), session.expiresAt());
        }
        UUID generation = UUID.randomUUID();
        db.update("UPDATE cityfix_demo.sessions SET generation = ?, resets = resets + 1 WHERE id = ?",
                generation, session.id());
        db.update("DELETE FROM cityfix_demo.actors WHERE session_id = ?", session.id());
        db.update("DELETE FROM cityfix_demo.categories WHERE session_id = ?", session.id());
        store.seed(session.id());
        return ticket(session.id(), generation, session.perspective(), session.now(), session.expiresAt());
    }

    @Transactional
    public void close(DemoTokens.Principal principal) {
        Session session = lock(principal);
        db.update("UPDATE cityfix_demo.sessions SET closed_at = ? WHERE id = ?",
                timestamp(session.now()), session.id());
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Session lock(DemoTokens.Principal principal) {
        var locked = db.query("""
                SELECT id, generation, created_at, expires_at, closed_at, perspective,
                    claims_created, mutations, switches, resets
                FROM cityfix_demo.sessions WHERE id = ? FOR UPDATE
                """, (row, index) -> new Session(
                row.getObject("id", UUID.class), row.getObject("generation", UUID.class),
                instant(row, "created_at"), instant(row, "expires_at"), instant(row, "closed_at"),
                Perspective.valueOf(row.getString("perspective")), row.getInt("claims_created"),
                row.getInt("mutations"), row.getInt("switches"), row.getInt("resets"), null), principal.id());
        if (locked.isEmpty()) {
            throw new DemoFailure(ApiError.UNAUTHORIZED);
        }
        Session session = locked.getFirst();
        Instant now = databaseTime();
        if (session.closedAt() != null || !session.expiresAt().isAfter(now) || !principal.tokenExpiresAt().isAfter(now)
                || !session.generation().equals(principal.generation())) {
            throw new DemoFailure(ApiError.UNAUTHORIZED);
        }
        return session.at(now);
    }

    @Transactional
    @Scheduled(fixedDelayString = "${cityfix.demo.cleanup-interval}")
    public int cleanup() {
        return db.update("""
                WITH expired AS (
                    SELECT id FROM cityfix_demo.sessions
                    WHERE closed_at IS NOT NULL OR expires_at <= clock_timestamp()
                    ORDER BY expires_at, id LIMIT ? FOR UPDATE SKIP LOCKED
                )
                DELETE FROM cityfix_demo.sessions session USING expired
                WHERE session.id = expired.id
                """, CLEANUP_BATCH);
    }

    void consumeMutation(Session session, boolean createsClaim) {
        if (session.mutations() >= settings.maxMutations()
                || (createsClaim && session.claimsCreated() >= settings.maxClaims())) {
            throw limited(session.now(), session.expiresAt());
        }
        db.update("UPDATE cityfix_demo.sessions SET mutations = mutations + 1, claims_created = claims_created + ? WHERE id = ?",
                createsClaim ? 1 : 0, session.id());
    }

    Quotas quotas(Session session) {
        return new Quotas(Math.max(0, settings.maxClaims() - session.claimsCreated()),
                Math.max(0, settings.maxMutations() - session.mutations()),
                Math.max(0, settings.maxSwitches() - session.switches()),
                Math.max(0, settings.maxResets() - session.resets()));
    }

    private Ticket ticket(UUID id, UUID generation, Perspective perspective, Instant now, Instant expiresAt) {
        Instant tokenExpiresAt = now.plus(settings.tokenTtl());
        if (tokenExpiresAt.isAfter(expiresAt)) {
            tokenExpiresAt = expiresAt;
        }
        tokenExpiresAt = tokenExpiresAt.truncatedTo(ChronoUnit.SECONDS);
        return new Ticket(tokens.issue(id, generation, now, tokenExpiresAt), perspective, expiresAt, tokenExpiresAt, now);
    }

    private Instant databaseTime() {
        return db.queryForObject("SELECT clock_timestamp()", (row, index) -> instant(row, "clock_timestamp"));
    }

    private static DemoFailure limited(Instant now, Instant until) {
        return new DemoFailure(ApiError.RATE_LIMITED, Math.max(1, Duration.between(now, until).toSeconds() + 1));
    }

    static Instant instant(ResultSet row, String column) throws SQLException {
        OffsetDateTime value = row.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static OffsetDateTime timestamp(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }

    private record Capacity(int active, Instant earliestExpiry) {}

    record Session(UUID id, UUID generation, Instant createdAt, Instant expiresAt, Instant closedAt,
                   Perspective perspective, int claimsCreated, int mutations, int switches, int resets, Instant now) {
        Session at(Instant instant) {
            return new Session(id, generation, createdAt, expiresAt, closedAt,
                    perspective, claimsCreated, mutations, switches, resets, instant);
        }
    }

    record Ticket(String token, Perspective perspective, Instant expiresAt, Instant tokenExpiresAt, Instant serverTime) {}
    record Quotas(int claims, int mutations, int switches, int resets) {}
}
