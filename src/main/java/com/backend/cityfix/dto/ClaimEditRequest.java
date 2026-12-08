package com.backend.cityfix.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ClaimEditRequest {
    @NotNull @PositiveOrZero
    private Long version;
    @NotBlank @Size(min = 5, max = 150)
    private String titulo;
    @NotBlank @Size(min = 10, max = 2000)
    private String descripcion;
    @Size(max = 255)
    private String ubicacion;
    @Size(max = 255)
    @Pattern(regexp = "^(https?://.+\\.(jpg|jpeg|png|gif|webp))?$")
    private String imagenUrl;
}
