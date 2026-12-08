package com.backend.cityfix.demo;

import com.backend.cityfix.config.ApiError;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.backend.cityfix.demo.DemoScenario.*;
import static com.backend.cityfix.demo.DemoSessions.Session;
import static com.backend.cityfix.demo.DemoStore.*;

@Service
@Profile("demo")
@Transactional
class DemoWorkspace {
    private final DemoSessions sessions;
    private final DemoStore store;

    DemoWorkspace(DemoSessions sessions, DemoStore store) {
        this.sessions = sessions;
        this.store = store;
    }

    public WorkspaceView workspace(DemoTokens.Principal principal) {
        Session session = sessions.lock(principal);
        int actor = session.perspective().actorId;
        List<Actor> users = session.perspective() == Perspective.ADMIN ? store.actors(session.id()) : List.of();
        List<NotificationView> notifications = session.perspective() == Perspective.CIUDADANO
                ? store.notifications(session.id(), actor) : List.of();
        return new WorkspaceView(session.perspective(), actor, actorName(actor), session.createdAt(), sessions.quotas(session),
                OPTIONS, store.categories(session.id()), store.claims(session.id(), actor, null, null, false),
                users, notifications);
    }

    public List<Claim> claims(DemoTokens.Principal principal, Category category, Status status, boolean mine) {
        Session session = sessions.lock(principal);
        return store.claims(session.id(), session.perspective().actorId, category, status, mine);
    }

    public Detail claim(DemoTokens.Principal principal, UUID id) {
        Session session = sessions.lock(principal);
        Claim claim = store.claim(session.id(), session.perspective().actorId, id);
        List<HistoryView> history = session.perspective() != Perspective.CIUDADANO || claim.authorId() == Perspective.CIUDADANO.actorId
                ? store.history(session.id(), id) : List.of();
        return new Detail(claim, store.comments(session.id(), id), history);
    }

    public Claim create(DemoTokens.Principal principal, Template template, Location location) {
        Session session = require(principal, Perspective.CIUDADANO);
        requireEnabledCategory(session, template);
        sessions.consumeMutation(session, true);
        int actor = session.perspective().actorId;
        UUID id = store.insertClaim(session.id(), actor, template, location, Status.PENDIENTE);
        return store.claim(session.id(), actor, id);
    }

    public Claim edit(DemoTokens.Principal principal, UUID id, long version, Template template, Location location) {
        Session session = require(principal, Perspective.CIUDADANO);
        int actor = session.perspective().actorId;
        Claim claim = store.claim(session.id(), actor, id);
        if (claim.authorId() != actor) {
            throw new DemoFailure(ApiError.NOT_FOUND);
        }
        requireVersion(claim, version);
        requireEnabledCategory(session, template);
        sessions.consumeMutation(session, false);
        store.editClaim(session.id(), id, version, template, location);
        return store.claim(session.id(), actor, id);
    }

    public Claim changeStatus(DemoTokens.Principal principal, UUID id, long version, Status status, Observation observation) {
        Session session = require(principal, Perspective.OPERADOR);
        int actor = session.perspective().actorId;
        Claim claim = store.claim(session.id(), actor, id);
        requireVersion(claim, version);
        if (claim.status() != status) {
            sessions.consumeMutation(session, false);
            store.changeStatus(session.id(), id, version, status);
            store.recordTransition(session.id(), id, actor, claim.authorId(), claim.status(), status, observation);
            return store.claim(session.id(), actor, id);
        }
        return claim;
    }

    public void delete(DemoTokens.Principal principal, UUID id, long version) {
        Session session = require(principal, Perspective.ADMIN);
        requireVersion(store.claim(session.id(), session.perspective().actorId, id), version);
        sessions.consumeMutation(session, false);
        store.deleteClaim(session.id(), id, version);
    }

    public void comment(DemoTokens.Principal principal, UUID id, CommentPreset preset) {
        Session session = require(principal, Perspective.CIUDADANO);
        int actor = session.perspective().actorId;
        store.claim(session.id(), actor, id);
        sessions.consumeMutation(session, false);
        store.addComment(session.id(), id, actor, preset);
    }

    public void react(DemoTokens.Principal principal, UUID id, boolean active) {
        Session session = require(principal, Perspective.CIUDADANO);
        int actor = session.perspective().actorId;
        if (store.claim(session.id(), actor, id).reacted() != active) {
            sessions.consumeMutation(session, false);
            store.setReaction(session.id(), id, actor, active);
        }
    }

    public void markRead(DemoTokens.Principal principal, long id) {
        Session session = require(principal, Perspective.CIUDADANO);
        int actor = session.perspective().actorId;
        if (!store.notificationRead(session.id(), actor, id)) {
            sessions.consumeMutation(session, false);
            store.markRead(session.id(), actor, id);
        }
    }

    public void category(DemoTokens.Principal principal, Category category, boolean enabled) {
        Session session = require(principal, Perspective.ADMIN);
        if (store.categoryEnabled(session.id(), category) != enabled) {
            sessions.consumeMutation(session, false);
            store.setCategory(session.id(), category, enabled);
        }
    }

    private void requireEnabledCategory(Session session, Template template) {
        if (!store.categoryEnabled(session.id(), template.category)) {
            throw new DemoFailure(ApiError.INVALID_INPUT);
        }
    }

    private Session require(DemoTokens.Principal principal, Perspective perspective) {
        Session session = sessions.lock(principal);
        if (session.perspective() != perspective) {
            throw new DemoFailure(ApiError.FORBIDDEN);
        }
        return session;
    }

    private static void requireVersion(Claim claim, long version) {
        if (claim.version() != version) {
            throw new DemoFailure(ApiError.CLAIM_VERSION_CONFLICT);
        }
    }

    record WorkspaceView(Perspective perspective, int actorId, String actorName, Instant createdAt,
                         DemoSessions.Quotas quotas, Options options, List<CategoryView> categories,
                         List<Claim> claims, List<Actor> users, List<NotificationView> notifications) {}
    record Detail(Claim claim, List<CommentView> comments, List<HistoryView> history) {}
}
