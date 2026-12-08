package com.backend.cityfix.dto;

import jakarta.validation.constraints.*;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Schema(description = "Datos para crear un reclamo.")
public class ClaimRequestDTO {

    @NotBlank(message = "El título es obligatorio")
    @Schema(description = "Título breve del reclamo.", example = "Luminaria fuera de servicio", minLength = 5, maxLength = 150)
    @Size(min = 5, max = 150)
    private String titulo;

    @NotBlank(message = "La descripción es obligatoria")
    @Schema(description = "Detalle del problema observado.", example = "La luminaria de la esquina está apagada desde hace tres noches.", minLength = 10, maxLength = 2000)
    @Size(min = 10, max = 2000)
    private String descripcion;

    @Schema(description = "Dirección o referencia del lugar.", example = "Av. San Martín 450", maxLength = 255)
    @Size(max = 255)
    private String ubicacion;

    @Schema(description = "URL de una imagen de referencia.", example = "https://example.com/evidencia.jpg", maxLength = 255)
    @Size(max = 255) @Pattern(regexp = "^(https?://.+\\.(jpg|jpeg|png|gif|webp))?$")
    private String imagenUrl;

    @NotNull(message = "La categoría es obligatoria")
    @Schema(description = "ID de una categoría existente.", example = "1")
    @Positive
    private Long categoriaId;
}
