package com.backend.cityfix.controller;

import com.backend.cityfix.security.AuthService;
import com.backend.cityfix.security.model.AuthRequest;
import com.backend.cityfix.security.model.AuthResponse;
import com.backend.cityfix.security.model.RegisterRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


import static com.backend.cityfix.config.OpenApiConfig.BAD_REQUEST;
import static com.backend.cityfix.config.OpenApiConfig.SERVER_ERROR;

@Tag(name = "Autenticación", description = "Registro de cuentas ciudadanas e inicio de sesión.")
@RestController
@Profile("!demo")
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(summary = "Iniciar sesión",
            description = "Acceso público. El token de respuesta se usa en Authorize.")
    @ApiResponse(responseCode = "200",
            description = "JWT emitido",
            content = @Content(schema = @Schema(implementation = AuthResponse.class)))
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @ApiResponse(responseCode = "401",
            description = "Credenciales incorrectas, cuenta inexistente o desactivada",
            content = @Content(examples = @ExampleObject(value = "{\"error\":\"Autenticación requerida o inválida\"}")))
    @ApiResponse(responseCode = "500", ref = SERVER_ERROR)
    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@jakarta.validation.Valid @RequestBody AuthRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @Operation(summary = "Registrar cuenta ciudadana",
            description = "Acceso público. Crea una cuenta CIUDADANO y devuelve un JWT.")
    @ApiResponse(responseCode = "201",
            description = "Cuenta creada y JWT emitido",
            content = @Content(schema = @Schema(implementation = AuthResponse.class)))
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @ApiResponse(responseCode = "500", ref = SERVER_ERROR)
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@jakarta.validation.Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerCitizen(request));
    }
}
