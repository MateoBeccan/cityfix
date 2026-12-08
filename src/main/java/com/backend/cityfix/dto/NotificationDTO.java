package com.backend.cityfix.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import com.backend.cityfix.model.NotificationType;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
@Schema(description = "Resumen de una notificación de la cuenta.")
public class NotificationDTO {

    @Schema(example = "12")
    private final Long id;
    @Schema(example = "Nuevo comentario")
    private final String titulo;
    @Schema(example = "Julián Soto comentó tu reclamo: Luminaria fuera de servicio")
    private final String mensaje;
    private final NotificationType tipo;
    @Schema(example = "false")
    private final boolean leido;
    @Schema(example = "2026-11-20T19:05:00")
    private final LocalDateTime fecha;
    @Schema(example = "42")
    private final Long reclamoId;
    @Schema(example = "Luminaria fuera de servicio")
    private final String reclamoTitulo;
}
