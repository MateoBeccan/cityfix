package com.backend.cityfix.controller;

import com.backend.cityfix.dto.CatalogView;
import com.backend.cityfix.dto.CatalogRequests;
import jakarta.validation.Valid;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import com.backend.cityfix.service.CategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static com.backend.cityfix.config.OpenApiConfig.BAD_REQUEST;
import static com.backend.cityfix.config.OpenApiConfig.BEARER;

@Tag(name = "Categorías", description = "Consulta y administración del catálogo de categorías.")
@SecurityRequirement(name = BEARER)
@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @Operation(summary = "Listar categorías",
            description = "Cualquier cuenta autenticada.")
    @ApiResponse(responseCode = "200", description = "Categorías disponibles")
    @GetMapping
    public ResponseEntity<List<CatalogView>> getAllCategories(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(categoryService.getAll(com.backend.cityfix.config.PageLimits.page(page, size, org.springframework.data.domain.Sort.by("id"))).stream().map(CatalogView::from).toList());
    }

    @Operation(summary = "Consultar categoría",
            description = "Cualquier cuenta autenticada.")
    @ApiResponse(responseCode = "200", description = "Categoría encontrada")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @ApiResponse(responseCode = "404",
            description = "Categoría inexistente",
            content = @Content)
    @GetMapping("/{id}")
    public ResponseEntity<CatalogView> getCategoryById(@Parameter(description = "ID de la categoría", example = "1") @PathVariable Long id) {
        return categoryService.getById(id)
                .map(CatalogView::from)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Operation(summary = "Crear categoría",
            description = "ADMIN. El nombre debe ser único.")
    @ApiResponse(responseCode = "200", description = "Categoría guardada")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CatalogView> createCategory(@Valid @RequestBody CatalogRequests.Category request) {
        return ResponseEntity.ok(CatalogView.from(categoryService.create(request)));
    }

    @Operation(summary = "Guardar categoría por ID",
            description = "ADMIN. El ID de la ruta identifica la categoría que se guarda.")
    @ApiResponse(responseCode = "200", description = "Categoría guardada")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CatalogView> updateCategory(@Parameter(description = "ID de la categoría", example = "1") @PathVariable Long id, @Valid @RequestBody CatalogRequests.Category request) {
        return ResponseEntity.ok(CatalogView.from(categoryService.update(id, request)));
    }

    @Operation(summary = "Eliminar categoría",
            description = "ADMIN.")
    @ApiResponse(responseCode = "200",
            description = "Solicitud de eliminación procesada",
            content = @Content)
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteCategory(@Parameter(description = "ID de la categoría", example = "1") @PathVariable Long id) {
        categoryService.delete(id);
        return ResponseEntity.ok().build();
    }
}