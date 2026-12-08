package com.backend.cityfix.dto;

import jakarta.validation.constraints.*;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Schema(description = "Texto de un nuevo comentario.")
public class CommentRequestDTO {

    @NotBlank(message = "El comentario no puede estar vacío.")
    @Schema(description = "Entre 3 y 500 caracteres tras quitar espacios de los extremos. Se aplican reglas de contenido.", example = "La luminaria sigue apagada esta noche.", minLength = 3, maxLength = 500)
    @Size(min = 3, max = 500)
    private String texto;
}
