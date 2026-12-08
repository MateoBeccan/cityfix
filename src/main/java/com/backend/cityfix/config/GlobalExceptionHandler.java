package com.backend.cityfix.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import jakarta.persistence.OptimisticLockException;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ApiError.Body> invalidFields(MethodArgumentNotValidException exception) {
        var details = new LinkedHashMap<String, String>();
        exception.getBindingResult().getFieldErrors()
                .forEach(field -> details.putIfAbsent(field.getField(), field.getDefaultMessage()));
        return ApiError.INVALID_INPUT.response(details);
    }

    @ExceptionHandler({IllegalArgumentException.class, HttpMessageNotReadableException.class,
            ConstraintViolationException.class, HandlerMethodValidationException.class,
            MethodArgumentTypeMismatchException.class, ServletRequestBindingException.class})
    ResponseEntity<ApiError.Body> invalidInput() {
        return ApiError.INVALID_INPUT.response();
    }

    @ExceptionHandler({OptimisticLockException.class, OptimisticLockingFailureException.class})
    ResponseEntity<ApiError.Body> versionConflict() {
        return ApiError.CLAIM_VERSION_CONFLICT.response();
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError.Body> conflict() {
        return ApiError.CONFLICT.response();
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiError.Body> forbidden() {
        return ApiError.FORBIDDEN.response();
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<ApiError.Body> unauthenticated(AuthenticationException exception) {
        return exception instanceof AuthenticationServiceException
                ? ApiError.INTERNAL_ERROR.response()
                : ApiError.UNAUTHORIZED.response();
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ApiError.Body> notFound() {
        return ApiError.NOT_FOUND.response();
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ApiError.Body> wrongMethod() {
        return ApiError.METHOD_NOT_ALLOWED.response();
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ApiError.Body> unsupportedMedia() {
        return ApiError.UNSUPPORTED_MEDIA_TYPE.response();
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<ApiError.Body> responseStatus(ResponseStatusException exception) {
        return switch (exception.getStatusCode().value()) {
            case 400 -> ApiError.INVALID_INPUT.response();
            case 403 -> ApiError.FORBIDDEN.response();
            case 404 -> ApiError.NOT_FOUND.response();
            case 409 -> ApiError.CONFLICT.response();
            default -> ApiError.INTERNAL_ERROR.response();
        };
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError.Body> internalError(Exception failure) {
        log.warn("Falló una solicitud ({})", failure.getClass().getSimpleName());
        return ApiError.INTERNAL_ERROR.response();
    }
}
