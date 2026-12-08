package com.backend.cityfix.demo;

import com.backend.cityfix.config.ApiError;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

import static com.backend.cityfix.demo.DemoScenario.*;
import static com.backend.cityfix.demo.DemoTokens.Principal;

@RestController
@RequestMapping("/api/demo")
@Profile("demo")
class DemoController {
    private final DemoSessions sessions;
    private final DemoWorkspace workspace;

    DemoController(DemoSessions sessions, DemoWorkspace workspace) {
        this.sessions = sessions;
        this.workspace = workspace;
    }

    @GetMapping("/community")
    List<CommunityClaim> community() {
        return COMMUNITY;
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    DemoSessions.Ticket start(@Valid @RequestBody SelectPerspective request) {
        return sessions.start(request.perspective());
    }

    @PutMapping("/session/perspective")
    DemoSessions.Ticket changePerspective(@AuthenticationPrincipal Principal user,
                                          @Valid @RequestBody SelectPerspective request) {
        return sessions.switchPerspective(user, request.perspective());
    }

    @PostMapping("/session/refresh")
    DemoSessions.Ticket refresh(@AuthenticationPrincipal Principal user) {
        return sessions.refresh(user);
    }

    @PostMapping("/session/reset")
    DemoSessions.Ticket reset(@AuthenticationPrincipal Principal user) {
        return sessions.reset(user);
    }

    @DeleteMapping("/session")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void close(@AuthenticationPrincipal Principal user) {
        sessions.close(user);
    }

    @GetMapping("/workspace")
    DemoWorkspace.WorkspaceView workspace(@AuthenticationPrincipal Principal user) {
        return workspace.workspace(user);
    }

    @GetMapping("/claims")
    List<DemoStore.Claim> claims(@AuthenticationPrincipal Principal user,
                                @RequestParam(required = false) Category category,
                                @RequestParam(required = false) Status status,
                                @RequestParam(defaultValue = "false") boolean mine) {
        return workspace.claims(user, category, status, mine);
    }

    @GetMapping("/claims/{id}")
    DemoWorkspace.Detail claim(@AuthenticationPrincipal Principal user, @PathVariable UUID id) {
        return workspace.claim(user, id);
    }

    @PostMapping("/claims")
    @ResponseStatus(HttpStatus.CREATED)
    DemoStore.Claim create(@AuthenticationPrincipal Principal user, @Valid @RequestBody CreateClaim request) {
        return workspace.create(user, request.template(), request.location());
    }

    @PutMapping("/claims/{id}")
    DemoStore.Claim edit(@AuthenticationPrincipal Principal user, @PathVariable UUID id,
                         @Valid @RequestBody EditClaim request) {
        return workspace.edit(user, id, request.version(), request.template(), request.location());
    }

    @PutMapping("/claims/{id}/status")
    DemoStore.Claim status(@AuthenticationPrincipal Principal user, @PathVariable UUID id,
                           @Valid @RequestBody ChangeStatus request) {
        return workspace.changeStatus(user, id, request.version(), request.status(), request.observation());
    }

    @DeleteMapping("/claims/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal Principal user, @PathVariable UUID id, @RequestParam @PositiveOrZero long version) {
        workspace.delete(user, id, version);
    }

    @PostMapping("/claims/{id}/comments")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void comment(@AuthenticationPrincipal Principal user, @PathVariable UUID id,
                 @Valid @RequestBody AddComment request) {
        workspace.comment(user, id, request.preset());
    }

    @PutMapping("/claims/{id}/reaction")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void reaction(@AuthenticationPrincipal Principal user, @PathVariable UUID id,
                  @Valid @RequestBody Reaction request) {
        workspace.react(user, id, request.active());
    }

    @PutMapping("/notifications/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void read(@AuthenticationPrincipal Principal user, @PathVariable @Positive long id) {
        workspace.markRead(user, id);
    }

    @PutMapping("/categories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void category(@AuthenticationPrincipal Principal user, @PathVariable Category id,
                  @Valid @RequestBody CategoryUpdate request) {
        workspace.category(user, id, request.enabled());
    }

    @ExceptionHandler(DemoFailure.class)
    ResponseEntity<ApiError.Body> failure(DemoFailure failure) {
        return failure.error.response(null, failure.retryAfter);
    }

    record SelectPerspective(@NotNull Perspective perspective) {}
    record CreateClaim(@NotNull Template template, @NotNull Location location) {}
    record EditClaim(@NotNull Template template, @NotNull Location location, @NotNull @PositiveOrZero Long version) {}
    record ChangeStatus(@NotNull Status status, @NotNull Observation observation, @NotNull @PositiveOrZero Long version) {}
    record AddComment(@NotNull CommentPreset preset) {}
    record Reaction(@NotNull Boolean active) {}
    record CategoryUpdate(@NotNull Boolean enabled) {}
}
