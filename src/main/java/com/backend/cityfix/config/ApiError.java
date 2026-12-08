package com.backend.cityfix.config;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.io.IOException;
import java.util.Map;

public enum ApiError {
    INVALID_INPUT(HttpStatus.BAD_REQUEST, "Datos de entrada inválidos"),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Autenticación requerida o inválida"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "No tienes permisos para realizar esta acción"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "Recurso no encontrado"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "Método no permitido"),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Formato de solicitud no soportado"),
    CONFLICT(HttpStatus.CONFLICT, "Los datos entran en conflicto con un registro existente"),
    CLAIM_VERSION_CONFLICT(HttpStatus.CONFLICT, "El reclamo cambió. Volvé a cargarlo"),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "Límite de solicitudes alcanzado"),
    DEMO_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "El inicio de sesiones de demostración está pausado"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno del servidor");

    private final HttpStatus status;
    private final String message;

    ApiError(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public ResponseEntity<Body> response() {
        return response(null);
    }

    public ResponseEntity<Body> response(Map<String, String> details) {
        return response(details, null);
    }

    public ResponseEntity<Body> response(Map<String, String> details, Long retryAfter) {
        var builder = ResponseEntity.status(status);
        if (this == UNAUTHORIZED) {
            builder.header("WWW-Authenticate", "Bearer");
        }
        if (retryAfter != null) {
            builder.header("Retry-After", retryAfter.toString());
        }
        return builder.body(new Body(name(), message, details));
    }

    public void write(HttpServletResponse response) throws IOException {
        response.setStatus(status.value());
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        if (this == UNAUTHORIZED) {
            response.setHeader("WWW-Authenticate", "Bearer");
        }
        response.getWriter().write("""
                {"code":"%s","error":"%s"}
                """.formatted(name(), message));
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Body(String code, String error, Map<String, String> details) {}
}
