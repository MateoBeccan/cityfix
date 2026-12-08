package com.backend.cityfix.controller;

import com.backend.cityfix.dto.NotificationDTO;
import com.backend.cityfix.service.NotificationService;
import lombok.RequiredArgsConstructor;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.backend.cityfix.dto.PageView;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.backend.cityfix.security.AccountIdentity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static com.backend.cityfix.config.OpenApiConfig.BAD_REQUEST;
import static com.backend.cityfix.config.OpenApiConfig.BEARER;

@Tag(name = "Notificaciones", description = "Consulta y gestión de notificaciones de la cuenta autenticada.")
@SecurityRequirement(name = BEARER)
@RestController
@RequestMapping("/api/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @Operation(summary = "Listar mis notificaciones",
            description = "Cualquier cuenta autenticada. Orden descendente por fecha.")
    @ApiResponse(responseCode = "200", description = "Notificaciones de la cuenta")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @GetMapping
    public ResponseEntity<List<NotificationDTO>> getNotifications(
            @Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity user) {

        return ResponseEntity.ok(
                notificationService.getNotifications(user.id())
        );
    }
    
    @Operation(summary = "Paginar mis notificaciones",
            description = "Cualquier cuenta autenticada. Orden descendente por fecha.")
    @ApiResponse(responseCode = "200", description = "Página de notificaciones")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @GetMapping("/paged")
    public ResponseEntity<PageView<NotificationDTO>> getNotificationsPaged(
            @Parameter(description = "Índice de página, desde cero.", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Cantidad de notificaciones por página, mayor que cero.", example = "10")
            @RequestParam(defaultValue = "10") int size,
            @Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity user) {

        Pageable pageable = com.backend.cityfix.config.PageLimits.page(page, size, org.springframework.data.domain.Sort.by("id").descending());
        return ResponseEntity.ok(
                PageView.from(notificationService.getNotificationsPaged(user.id(), pageable))
        );
    }

    @Operation(summary = "Listar mis notificaciones sin leer",
            description = "Cualquier cuenta autenticada.")
    @ApiResponse(responseCode = "200", description = "Notificaciones sin leer")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @GetMapping("/unread")
    public ResponseEntity<List<NotificationDTO>> getUnread(
            @Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity user) {

        return ResponseEntity.ok(
                notificationService.getUnreadNotifications(user.id())
        );
    }

    @Operation(summary = "Contar mis notificaciones sin leer",
            description = "Cualquier cuenta autenticada.")
    @ApiResponse(responseCode = "200",
            description = "Cantidad de notificaciones sin leer",
            content = @Content(schema = @Schema(type = "integer", format = "int64", example = "3")))
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @GetMapping("/unread-count")
    public ResponseEntity<Long> getUnreadCount(
            @Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity user) {

        return ResponseEntity.ok(
                notificationService.getUnreadCount(user.id())
        );
    }

    @Operation(summary = "Marcar todas mis notificaciones como leídas",
            description = "Cualquier cuenta autenticada.")
    @ApiResponse(responseCode = "200",
            description = "Notificaciones actualizadas",
            content = @Content)
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @PostMapping("/mark-all-read")
    public ResponseEntity<Void> markAllAsRead(
            @Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity user) {

        notificationService.markAsRead(user.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Borrar todas mis notificaciones",
            description = "Cualquier cuenta autenticada.")
    @ApiResponse(responseCode = "200",
            description = "Notificaciones eliminadas",
            content = @Content)
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @PostMapping("/clear")
    public ResponseEntity<Void> clearAll(
            @Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity user) {

        notificationService.clearAll(user.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Consultar una notificación",
            description = "Cualquier cuenta autenticada, solo si la notificación le pertenece. Una notificación ajena o inexistente produce 404.")
    @ApiResponse(responseCode = "200", description = "Detalle de la notificación")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @GetMapping("/{id}")
    public ResponseEntity<NotificationDTO> getNotificationById(
            @Parameter(description = "ID de la notificación", example = "1") @PathVariable Long id,
            @Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity user) {

        return ResponseEntity.ok(
                notificationService.getNotification(id, user.id())
        );
    }

    @Operation(summary = "Marcar una notificación como leída",
            description = "Cualquier cuenta autenticada, solo si la notificación le pertenece. Una notificación ajena o inexistente produce 404.")
    @ApiResponse(responseCode = "200",
            description = "Notificación actualizada",
            content = @Content)
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @PostMapping("/{id}/read")
    public ResponseEntity<Void> markOneAsRead(
            @Parameter(description = "ID de la notificación", example = "1") @PathVariable Long id,
            @Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity user) {

        notificationService.markOneAsRead(id, user.id());
        return ResponseEntity.ok().build();
    }
}
