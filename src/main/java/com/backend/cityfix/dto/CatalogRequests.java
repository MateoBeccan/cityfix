package com.backend.cityfix.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class CatalogRequests {
    private CatalogRequests() {}

    public record Category(@NotBlank @Size(max = 100) String nombre, @Size(max = 255) String descripcion) {}
    public record Name(@NotBlank @Size(max = 50) String nombre) {}
}
