package com.backend.cityfix.demo;

import com.backend.cityfix.config.ApiError;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.backend.cityfix.demo.DemoScenario.*;
import static com.backend.cityfix.demo.DemoSessions.instant;

@Repository
@Profile("demo")
class DemoStore {
    private static final String CLAIMS = """
            SELECT claim.*,
                (SELECT count(*) FROM cityfix_demo.comments comment
                    WHERE (comment.session_id, comment.claim_id) = (claim.session_id, claim.id)) AS comments,
                (SELECT count(*) FROM cityfix_demo.reactions reaction
                    WHERE (reaction.session_id, reaction.claim_id) = (claim.session_id, claim.id)) AS reactions,
                EXISTS (SELECT 1 FROM cityfix_demo.reactions reaction
                    WHERE (reaction.session_id, reaction.claim_id) = (claim.session_id, claim.id)
                        AND reaction.actor_id = ?) AS reacted
            FROM cityfix_demo.claims claim WHERE claim.session_id = ?
            """;

    private final JdbcTemplate db;

    DemoStore(JdbcTemplate db) {
        this.db = db;
    }

    void seed(UUID sessionId) {
        db.batchUpdate("INSERT INTO cityfix_demo.actors (session_id, id) VALUES (?, ?)",
                ACTORS.stream().map(actor -> new Object[]{sessionId, actor.id()}).toList());
        db.batchUpdate("INSERT INTO cityfix_demo.categories (session_id, id) VALUES (?, ?)",
                List.of(Category.values()).stream().map(category -> new Object[]{sessionId, category.name()}).toList());

        List<UUID> claimIds = new ArrayList<>();
        for (Seed seed : SEEDS) {
            claimIds.add(insertClaim(sessionId, seed.authorId(), seed.template(), seed.location(), seed.status()));
        }
        addComment(sessionId, claimIds.getFirst(), 4, CommentPreset.CONFIRMO);
        addComment(sessionId, claimIds.get(1), 1, CommentPreset.GRACIAS);
        setReaction(sessionId, claimIds.getFirst(), 4, true);
        setReaction(sessionId, claimIds.get(1), 1, true);
        recordTransition(sessionId, claimIds.getFirst(), 2, 1,
                Status.PENDIENTE, Status.EN_PROCESO, Observation.INTERVENCION);
        recordTransition(sessionId, claimIds.get(2), 2, 1,
                Status.EN_PROCESO, Status.RESUELTO, Observation.VERIFICACION);
    }

    UUID insertClaim(UUID sessionId, int authorId, Template template, Location location, Status status) {
        UUID id = UUID.randomUUID();
        db.update("""
                INSERT INTO cityfix_demo.claims (session_id, id, author_id, category_id, template_id, location_id, status)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, sessionId, id, authorId, template.category.name(), template.name(), location.name(), status.name());
        return id;
    }

    Claim claim(UUID sessionId, int actorId, UUID id) {
        return db.query(CLAIMS + " AND claim.id = ?", this::claimView, actorId, sessionId, id).stream()
                .findFirst().orElseThrow(() -> new DemoFailure(ApiError.NOT_FOUND));
    }

    List<Claim> claims(UUID sessionId, int actorId, Category category, Status status, boolean mine) {
        return db.query(CLAIMS + """
                 AND claim.category_id = COALESCE(?, claim.category_id)
                 AND claim.status = COALESCE(?, claim.status)
                 AND claim.author_id = COALESCE(?, claim.author_id)
                 ORDER BY claim.created_at DESC, claim.id
                """, this::claimView, actorId, sessionId, category == null ? null : category.name(),
                status == null ? null : status.name(), mine ? actorId : null);
    }

    private Claim claimView(ResultSet row, int index) throws SQLException {
        Template template = Template.valueOf(row.getString("template_id"));
        Location location = Location.valueOf(row.getString("location_id"));
        Status status = Status.valueOf(row.getString("status"));
        int author = row.getInt("author_id");
        return new Claim(row.getObject("id", UUID.class), row.getLong("version"), template, location,
                template.title, template.description, template.category, template.category.label, location.label,
                status, status.label, author, actorName(author), instant(row, "created_at"),
                row.getInt("comments"), row.getInt("reactions"), row.getBoolean("reacted"));
    }

    void editClaim(UUID sessionId, UUID id, long version, Template template, Location location) {
        checkVersion(db.update("""
                UPDATE cityfix_demo.claims SET category_id = ?, template_id = ?, location_id = ?, version = version + 1
                WHERE session_id = ? AND id = ? AND version = ?
                """, template.category.name(), template.name(), location.name(), sessionId, id, version));
    }

    void changeStatus(UUID sessionId, UUID id, long version, Status status) {
        checkVersion(db.update("""
                UPDATE cityfix_demo.claims SET status = ?, version = version + 1
                WHERE session_id = ? AND id = ? AND version = ?
                """, status.name(), sessionId, id, version));
    }

    void deleteClaim(UUID sessionId, UUID id, long version) {
        checkVersion(db.update("DELETE FROM cityfix_demo.claims WHERE session_id = ? AND id = ? AND version = ?",
                sessionId, id, version));
    }

    private static void checkVersion(int changed) {
        if (changed != 1) {
            throw new DemoFailure(ApiError.CLAIM_VERSION_CONFLICT);
        }
    }

    void addComment(UUID sessionId, UUID claimId, int actorId, CommentPreset preset) {
        db.update("INSERT INTO cityfix_demo.comments (session_id, claim_id, actor_id, preset) VALUES (?, ?, ?, ?)",
                sessionId, claimId, actorId, preset.name());
    }

    List<CommentView> comments(UUID sessionId, UUID claimId) {
        return db.query("""
                SELECT id, actor_id, preset, created_at FROM cityfix_demo.comments
                WHERE session_id = ? AND claim_id = ? ORDER BY id
                """, (row, index) -> new CommentView(row.getLong("id"), actorName(row.getInt("actor_id")),
                CommentPreset.valueOf(row.getString("preset")).label, instant(row, "created_at")), sessionId, claimId);
    }

    void setReaction(UUID sessionId, UUID claimId, int actorId, boolean active) {
        if (active) {
            db.update("INSERT INTO cityfix_demo.reactions VALUES (?, ?, ?) ON CONFLICT DO NOTHING",
                    sessionId, claimId, actorId);
        } else {
            db.update("DELETE FROM cityfix_demo.reactions WHERE session_id = ? AND claim_id = ? AND actor_id = ?",
                    sessionId, claimId, actorId);
        }
    }

    void recordTransition(UUID sessionId, UUID claimId, int actorId, int authorId,
                          Status previous, Status next, Observation observation) {
        db.update("""
                INSERT INTO cityfix_demo.history (session_id, claim_id, actor_id, previous_status, status, observation)
                VALUES (?, ?, ?, ?, ?, ?)
                """, sessionId, claimId, actorId, previous.name(), next.name(), observation.name());
        db.update("INSERT INTO cityfix_demo.notifications (session_id, claim_id, recipient_id, status) VALUES (?, ?, ?, ?)",
                sessionId, claimId, authorId, next.name());
    }

    List<HistoryView> history(UUID sessionId, UUID claimId) {
        return db.query("""
                SELECT id, actor_id, previous_status, status, observation, created_at
                FROM cityfix_demo.history WHERE session_id = ? AND claim_id = ? ORDER BY id DESC
                """, (row, index) -> new HistoryView(row.getLong("id"), actorName(row.getInt("actor_id")),
                Status.valueOf(row.getString("previous_status")).label, Status.valueOf(row.getString("status")).label,
                Observation.valueOf(row.getString("observation")).label, instant(row, "created_at")), sessionId, claimId);
    }

    List<NotificationView> notifications(UUID sessionId, int actorId) {
        return db.query("""
                SELECT notification.id, notification.claim_id, notification.status, notification.is_read,
                    notification.created_at, claim.template_id
                FROM cityfix_demo.notifications notification JOIN cityfix_demo.claims claim
                    ON (claim.session_id, claim.id) = (notification.session_id, notification.claim_id)
                WHERE notification.session_id = ? AND notification.recipient_id = ? ORDER BY notification.id DESC
                """, (row, index) -> new NotificationView(row.getLong("id"), row.getObject("claim_id", UUID.class),
                Template.valueOf(row.getString("template_id")).title, Status.valueOf(row.getString("status")).label,
                row.getBoolean("is_read"), instant(row, "created_at")), sessionId, actorId);
    }

    boolean notificationRead(UUID sessionId, int actorId, long id) {
        return db.query("""
                SELECT is_read FROM cityfix_demo.notifications
                WHERE session_id = ? AND recipient_id = ? AND id = ?
                """, (row, index) -> row.getBoolean("is_read"), sessionId, actorId, id).stream().findFirst()
                .orElseThrow(() -> new DemoFailure(ApiError.NOT_FOUND));
    }

    void markRead(UUID sessionId, int actorId, long id) {
        db.update("UPDATE cityfix_demo.notifications SET is_read = true WHERE session_id = ? AND recipient_id = ? AND id = ?",
                sessionId, actorId, id);
    }

    List<Actor> actors(UUID sessionId) {
        return db.query("SELECT id FROM cityfix_demo.actors WHERE session_id = ? ORDER BY id",
                (row, index) -> ACTORS.get(row.getInt("id") - 1), sessionId);
    }

    List<CategoryView> categories(UUID sessionId) {
        return db.query("SELECT id, enabled FROM cityfix_demo.categories WHERE session_id = ?", (row, index) -> {
            Category category = Category.valueOf(row.getString("id"));
            return new CategoryView(category, category.label, row.getBoolean("enabled"));
        }, sessionId).stream().sorted(java.util.Comparator.comparing(CategoryView::id)).toList();
    }

    boolean categoryEnabled(UUID sessionId, Category category) {
        return Boolean.TRUE.equals(db.queryForObject(
                "SELECT enabled FROM cityfix_demo.categories WHERE session_id = ? AND id = ?",
                Boolean.class, sessionId, category.name()));
    }

    void setCategory(UUID sessionId, Category category, boolean enabled) {
        db.update("UPDATE cityfix_demo.categories SET enabled = ? WHERE session_id = ? AND id = ?",
                enabled, sessionId, category.name());
    }

    record Claim(UUID id, long version, Template template, Location location, String title, String description,
                 Category category, String categoryLabel, String locationLabel, Status status, String statusLabel,
                 int authorId, String author, Instant createdAt, int comments, int reactions, boolean reacted) {}
    record CommentView(long id, String author, String text, Instant createdAt) {}
    record HistoryView(long id, String author, String previousStatus, String status, String observation, Instant createdAt) {}
    record NotificationView(long id, UUID claimId, String title, String status, boolean read, Instant createdAt) {}
    record CategoryView(Category id, String label, boolean enabled) {}
}
