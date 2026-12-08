package com.backend.cityfix.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "Cambio de estado y motivo opcional.")
public class StatusUpdateRequest {

    @jakarta.validation.constraints.NotNull
    @jakarta.validation.constraints.PositiveOrZero
    private Long version;

    @Size(max = 100)
    @NotBlank(message = "El estado no puede estar vacío")
    @Schema(description = "Nombre de un estado existente.", example = "En Proceso")
    private String estadoNombre;

    @Size(max = 500, message = "La descripción no puede superar 500 caracteres")
    @Schema(description = "Motivo que quedará registrado en el historial.", example = "Se derivó el reclamo al equipo de mantenimiento.")
    private String descripcion;
}
