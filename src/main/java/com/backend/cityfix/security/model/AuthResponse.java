package com.backend.cityfix.security.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
@Schema(description = "Token emitido al iniciar sesión o registrar una cuenta.")
public class AuthResponse {
    @Schema(description = "JWT firmado. Usalo en el encabezado Authorization como Bearer.")
    private String token;
}