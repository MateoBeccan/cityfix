package com.backend.cityfix.controller;

import com.backend.cityfix.dto.CatalogView;
import com.backend.cityfix.dto.CatalogRequests;
import jakarta.validation.Valid;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import com.backend.cityfix.service.RoleService;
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

@Tag(name = "Roles", description = "Administración del catálogo de roles.")
@SecurityRequirement(name = BEARER)
@RestController
@RequestMapping("/api/roles")
@PreAuthorize("hasRole('ADMIN')")
public class RoleController {

    private final RoleService roleService;

    public RoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    @Operation(summary = "Listar roles",
            description = "ADMIN.")
    @ApiResponse(responseCode = "200", description = "Roles disponibles")
    @GetMapping
    public ResponseEntity<List<CatalogView>> getAllRoles(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(roleService.getAll(com.backend.cityfix.config.PageLimits.page(page, size, org.springframework.data.domain.Sort.by("id"))).stream().map(CatalogView::from).toList());
    }

    @Operation(summary = "Consultar rol",
            description = "ADMIN.")
    @ApiResponse(responseCode = "200", description = "Rol encontrado")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @ApiResponse(responseCode = "404",
            description = "Rol inexistente",
            content = @Content)
    @GetMapping("/{id}")
    public ResponseEntity<CatalogView> getRoleById(@Parameter(description = "ID del rol", example = "1") @PathVariable Long id) {
        return roleService.getById(id)
                .map(CatalogView::from)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Operation(summary = "Crear rol",
            description = "ADMIN. El nombre debe ser único.")
    @ApiResponse(responseCode = "200", description = "Rol guardado")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @PostMapping
    public ResponseEntity<CatalogView> createRole(@Valid @RequestBody CatalogRequests.Name request) {
        return ResponseEntity.ok(CatalogView.from(roleService.create(request)));
    }

    @Operation(summary = "Guardar rol por ID",
            description = "ADMIN. El ID de la ruta identifica el rol que se guarda.")
    @ApiResponse(responseCode = "200", description = "Rol guardado")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @PutMapping("/{id}")
    public ResponseEntity<CatalogView> updateRole(@Parameter(description = "ID del rol", example = "1") @PathVariable Long id, @Valid @RequestBody CatalogRequests.Name request) {
        return ResponseEntity.ok(CatalogView.from(roleService.update(id, request)));
    }

    @Operation(summary = "Eliminar rol",
            description = "ADMIN.")
    @ApiResponse(responseCode = "200",
            description = "Solicitud de eliminación procesada",
            content = @Content)
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteRole(@Parameter(description = "ID del rol", example = "1") @PathVariable Long id) {
        roleService.delete(id);
        return ResponseEntity.ok().build();
    }
}