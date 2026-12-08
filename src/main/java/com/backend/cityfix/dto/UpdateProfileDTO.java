package com.backend.cityfix.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(description = "Datos del perfil de la cuenta autenticada.")
public class UpdateProfileDTO {

    @NotBlank(message = "El nombre es obligatorio.")
    @Size(min = 2, max = 40, message = "El nombre debe tener entre 2 y 40 caracteres.")
    @Pattern(
            regexp = "^[A-Za-zÁÉÍÓÚáéíóúÑñ ]+$",
            message = "El nombre solo puede contener letras y espacios."
    )
    @Schema(description = "Nombre con letras y espacios.", example = "Lucía Pérez")
    private String nombre;

    @NotBlank(message = "El email es obligatorio.")
    @Size(max = 100)
    @Email(message = "El formato del email no es válido.")
    @Schema(description = "Nuevo correo de la cuenta.", example = "lucia@example.com")
    private String email;

    @Size(min = 6, max = 72, message = "La contraseña debe tener al menos 6 caracteres.")
    @Pattern(
            regexp = "^(?=.*[A-Za-z])(?=.*\\d).*$",
            message = "La contraseña debe incluir al menos una letra y un número."
    )
    @Schema(description = "Contraseña nueva opcional. Debe incluir una letra y un número.", example = "Ciudad2026", format = "password", accessMode = Schema.AccessMode.WRITE_ONLY)
    private String password; // opcional
}
