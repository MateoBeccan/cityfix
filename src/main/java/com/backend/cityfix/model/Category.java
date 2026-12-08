package com.backend.cityfix.model;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "categorias")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Schema(description = "Categoría del catálogo de reclamos.")
public class Category {

    @Id
    @Column(name = "id_categoria")
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Schema(description = "Identificador de la categoría.", example = "1")
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    @Schema(description = "Nombre único de la categoría.", example = "Alumbrado Público", maxLength = 100)
    private String nombre;

    @Column(length = 255)
    @Schema(description = "Detalle opcional.", example = "Problemas con el alumbrado de calles y espacios públicos", maxLength = 255)
    private String descripcion;
}