package com.backend.cityfix.controller;

import com.backend.cityfix.dto.CatalogView;
import com.backend.cityfix.dto.CatalogRequests;
import jakarta.validation.Valid;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import com.backend.cityfix.service.StatusService;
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

@Tag(name = "Estados", description = "Catálogo de estados que puede tener un reclamo.")
@SecurityRequirement(name = BEARER)
@RestController
@RequestMapping("/api/statuses")
public class StatusController {

    private final StatusService statusService;

    public StatusController(StatusService statusService) {
        this.statusService = statusService;
    }

    @Operation(summary = "Listar estados",
            description = "OPERADOR o ADMIN.")
    @ApiResponse(responseCode = "200", description = "Estados disponibles")
    @GetMapping
    @PreAuthorize("hasAnyRole('OPERADOR', 'ADMIN')")
    public ResponseEntity<List<CatalogView>> getAllStatuses(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(statusService.getAll(com.backend.cityfix.config.PageLimits.page(page, size, org.springframework.data.domain.Sort.by("id"))).stream().map(CatalogView::from).toList());
    }

    @Operation(summary = "Consultar estado",
            description = "OPERADOR o ADMIN.")
    @ApiResponse(responseCode = "200", description = "Estado encontrado")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @ApiResponse(responseCode = "404",
            description = "Estado inexistente",
            content = @Content)
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('OPERADOR', 'ADMIN')")
    public ResponseEntity<CatalogView> getStatusById(@Parameter(description = "ID del estado", example = "1") @PathVariable Long id) {
        return statusService.getById(id)
                .map(CatalogView::from)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Operation(summary = "Crear estado",
            description = "ADMIN. El nombre debe ser único.")
    @ApiResponse(responseCode = "200", description = "Estado guardado")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CatalogView> createStatus(@Valid @RequestBody CatalogRequests.Name request) {
        return ResponseEntity.ok(CatalogView.from(statusService.create(request)));
    }

    @Operation(summary = "Guardar estado por ID",
            description = "ADMIN. El ID de la ruta identifica el estado que se guarda.")
    @ApiResponse(responseCode = "200", description = "Estado guardado")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CatalogView> updateStatus(@Parameter(description = "ID del estado", example = "1") @PathVariable Long id, @Valid @RequestBody CatalogRequests.Name request) {
        return ResponseEntity.ok(CatalogView.from(statusService.update(id, request)));
    }

    @Operation(summary = "Eliminar estado",
            description = "ADMIN.")
    @ApiResponse(responseCode = "200",
            description = "Solicitud de eliminación procesada",
            content = @Content)
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteStatus(@Parameter(description = "ID del estado", example = "1") @PathVariable Long id) {
        statusService.delete(id);
        return ResponseEntity.ok().build();
    }
}