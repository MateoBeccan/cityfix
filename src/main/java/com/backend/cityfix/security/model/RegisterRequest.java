package com.backend.cityfix.security.model;

import jakarta.validation.constraints.*;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
@Schema(description = "Datos de registro de una cuenta ciudadana.")
public class RegisterRequest {
    @Schema(description = "Nombre de la persona.", example = "Lucía Pérez", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank @Size(min = 2, max = 100)
    private String nombre;
    @Schema(description = "Correo disponible para registrar la cuenta.", example = "lucia@example.com", format = "email", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank @Email @Size(max = 100)
    private String email;
    @Schema(description = "Contraseña para la nueva cuenta.", example = "Ciudad2026", format = "password", accessMode = Schema.AccessMode.WRITE_ONLY, requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank @Size(min = 6, max = 72)
    private String password;
}