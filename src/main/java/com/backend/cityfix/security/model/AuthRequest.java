package com.backend.cityfix.security.model;

import jakarta.validation.constraints.*;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

@Getter @Setter
@Schema(description = "Credenciales de una cuenta registrada.")
public class AuthRequest {
    @Schema(description = "Correo de la cuenta.", example = "lucia@example.com", format = "email", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank @Email @Size(max = 100)
    private String email;
    @Schema(description = "Contraseña de la cuenta.", example = "Ciudad2026", format = "password", accessMode = Schema.AccessMode.WRITE_ONLY, requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank @Size(max = 72)
    private String password;
}
