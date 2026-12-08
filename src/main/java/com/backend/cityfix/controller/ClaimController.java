package com.backend.cityfix.controller;

import com.backend.cityfix.dto.ClaimDTO;
import com.backend.cityfix.dto.ClaimRequestDTO;
import com.backend.cityfix.dto.CommentDTO;
import com.backend.cityfix.dto.CommentRequestDTO;
import com.backend.cityfix.dto.StatusUpdateRequest;
import com.backend.cityfix.service.ClaimService;
import com.backend.cityfix.service.CommentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import com.backend.cityfix.dto.ClaimView;
import com.backend.cityfix.dto.PageView;
import com.backend.cityfix.security.AccountIdentity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

import static com.backend.cityfix.config.OpenApiConfig.BAD_REQUEST;
import static com.backend.cityfix.config.OpenApiConfig.BEARER;
import static com.backend.cityfix.config.OpenApiConfig.INVALID_INPUT;

@Tag(name = "Reclamos", description = "Creación, seguimiento y gestión de reclamos urbanos.")
@RestController
@RequestMapping("/api/claims")
public class ClaimController {

    private final ClaimService claimService;
    private final CommentService commentService;

    public ClaimController(ClaimService claimService, CommentService commentService) {
        this.claimService = claimService;
        this.commentService = commentService;
    }

    @Operation(summary = "Crear reclamo",
            description = "CIUDADANO. Se asignan el usuario autenticado y el estado inicial Pendiente.")
    @SecurityRequirement(name = BEARER)
    @ApiResponse(responseCode = "200", description = "Reclamo creado")
    @ApiResponse(responseCode = "400", ref = INVALID_INPUT)
    @PostMapping
    @PreAuthorize("hasRole('CIUDADANO')")
    public ResponseEntity<ClaimView> createClaim(
            @Valid @RequestBody ClaimRequestDTO dto,
            @Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity account) {

        return ResponseEntity.ok(
                ClaimView.from(claimService.createForUser(dto, account.id()))
        );
    }

    @Operation(summary = "Listar mis reclamos",
            description = "CIUDADANO. Devuelve únicamente los reclamos de la cuenta.")
    @SecurityRequirement(name = BEARER)
    @ApiResponse(responseCode = "200", description = "Reclamos propios")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @GetMapping("/my-claims")
    @PreAuthorize("hasRole('CIUDADANO')")
    public ResponseEntity<List<ClaimDTO>> getMyClaims(@Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity account,
                                                     @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(claimService.getMyClaimsDTO(account.id(), page, size));
    }

    @Operation(summary = "Eliminar un reclamo propio",
            description = "CIUDADANO titular del reclamo.")
    @SecurityRequirement(name = BEARER)
    @ApiResponse(responseCode = "200",
            description = "Reclamo eliminado",
            content = @Content)
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('CIUDADANO')")
    public ResponseEntity<Void> deleteClaim(@Parameter(description = "ID del reclamo", example = "1") @PathVariable Long id,
                                            @Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity account, @RequestParam @jakarta.validation.constraints.PositiveOrZero long version) {
        claimService.deleteOwned(id, account.id(), version);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Listar reclamos",
            description = "OPERADOR o ADMIN.")
    @SecurityRequirement(name = BEARER)
    @ApiResponse(responseCode = "200", description = "Reclamos registrados")
    @GetMapping
    @PreAuthorize("hasAnyRole('OPERADOR','ADMIN')")
    public ResponseEntity<List<ClaimView>> getAllClaims(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(claimService.getAll(com.backend.cityfix.config.PageLimits.page(page, size, org.springframework.data.domain.Sort.by("id").descending())).stream().map(ClaimView::from).toList());
    }

    @Operation(summary = "Consultar reclamo",
            description = "OPERADOR o ADMIN. CIUDADANO solo si el reclamo le pertenece.")
    @SecurityRequirement(name = BEARER)
    @ApiResponse(responseCode = "200", description = "Reclamo encontrado")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @ApiResponse(responseCode = "404",
            description = "Reclamo inexistente",
            content = @Content)
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('OPERADOR','ADMIN') or (hasRole('CIUDADANO') and @claimService.isOwner(#id, principal.id))")
    public ResponseEntity<ClaimView> getClaimById(@Parameter(description = "ID del reclamo", example = "1") @PathVariable Long id) {
        return claimService.getById(id)
                .map(ClaimView::from)
                .map(ResponseEntity::ok)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Operation(summary = "Cambiar el estado de un reclamo",
            description = "OPERADOR o ADMIN. Registra el cambio en el historial.")
    @SecurityRequirement(name = BEARER)
    @ApiResponse(responseCode = "200", description = "Reclamo actualizado")
    @ApiResponse(responseCode = "400", ref = INVALID_INPUT)
    @ApiResponse(responseCode = "409", description = "La versión del reclamo cambió")
    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('OPERADOR','ADMIN')")
    public ResponseEntity<ClaimView> updateClaimStatus(
            @Parameter(description = "ID del reclamo", example = "1") @PathVariable Long id,
            @Valid @RequestBody StatusUpdateRequest request,
            @Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity account) {

        return ResponseEntity.ok(
                ClaimView.from(claimService.updateStatusByName(
                        id,
                        request.getEstadoNombre(),
                        request.getDescripcion(),
                        account.id(),
                        request.getVersion()
                ))
        );
    }

    @Operation(summary = "Editar un reclamo",
            description = "CIUDADANO o ADMIN titular. El servicio exige que el reclamo sea propio. Se actualizan título, descripción, ubicación e imagen. La versión del reclamo es obligatoria.")
    @SecurityRequirement(name = BEARER)
    @ApiResponse(responseCode = "200", description = "Reclamo actualizado")
    @ApiResponse(responseCode = "400", ref = INVALID_INPUT)
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','CIUDADANO') and @claimService.isOwner(#id, principal.id)")
    public ResponseEntity<ClaimView> updateClaim(
            @Parameter(description = "ID del reclamo", example = "1") @PathVariable Long id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @Content(examples = @ExampleObject(value = """
                    {
                      "titulo": "Luminaria fuera de servicio",
                      "descripcion": "La luminaria de la esquina sigue apagada.",
                      "ubicacion": "Av. San Martín 450",
                      "imagenUrl": "https://example.com/evidencia.jpg",
                      "version": 0
                    }
                    """)))
            @Valid @RequestBody com.backend.cityfix.dto.ClaimEditRequest claim,
            @Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity account) {

        return ResponseEntity.ok(
                ClaimView.from(claimService.updateClaim(id, claim, account.id()))
        );
    }

    @Operation(summary = "Eliminar un reclamo como administrador",
            description = "ADMIN. Puede eliminar reclamos de otras cuentas.")
    @SecurityRequirement(name = BEARER)
    @ApiResponse(responseCode = "200",
            description = "Reclamo eliminado",
            content = @Content)
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @DeleteMapping("/admin/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteClaimAsAdmin(@Parameter(description = "ID del reclamo", example = "1") @PathVariable Long id,
            @RequestParam @jakarta.validation.constraints.PositiveOrZero long version) {
        claimService.delete(id, version);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Eliminar un reclamo como operador",
            description = "OPERADOR. Puede eliminar reclamos de otras cuentas.")
    @SecurityRequirement(name = BEARER)
    @ApiResponse(responseCode = "200",
            description = "Reclamo eliminado",
            content = @Content)
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @DeleteMapping("/operator/{id}")
    @PreAuthorize("hasRole('OPERADOR')")
    public ResponseEntity<Void> deleteClaimAsOperator(@Parameter(description = "ID del reclamo", example = "1") @PathVariable Long id,
            @RequestParam @jakarta.validation.constraints.PositiveOrZero long version) {
        claimService.delete(id, version);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Consultar historial de estados",
            description = "OPERADOR o ADMIN. CIUDADANO solo si el reclamo le pertenece.")
    @SecurityRequirement(name = BEARER)
    @ApiResponse(responseCode = "200", description = "Cambios de estado en orden descendente")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @GetMapping("/{id}/history")
    @PreAuthorize("hasAnyRole('OPERADOR','ADMIN') or (hasRole('CIUDADANO') and @claimService.isOwner(#id, principal.id))")
    public ResponseEntity<List<ClaimView.History>> getClaimHistory(@Parameter(description = "ID del reclamo", example = "1") @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(claimService.getClaimHistory(id, page, size).stream().map(ClaimView.History::from).toList());
    }

    @Operation(summary = "Consultar el feed público",
            description = "Acceso público. El JWT es opcional y personaliza el indicador likedByUser.",
            tags = "Feed",
            operationId = "getPublicFeed", security = @SecurityRequirement(name = BEARER))
    @ApiResponse(responseCode = "200", description = "Página de reclamos")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @GetMapping("/feed")
    public PageView<ClaimDTO> feed(
            @Parameter(description = "Índice de página, desde cero.", example = "0")
            @RequestParam(defaultValue = "0") int page,
            @Parameter(description = "Cantidad de reclamos por página, mayor que cero.", example = "20")
            @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "Nombre del estado.", example = "Pendiente")
            @RequestParam(required = false) String estado,
            @Parameter(description = "Nombre de la categoría.", example = "Alumbrado Público")
            @RequestParam(required = false) String categoria,
            @Parameter(description = "recientes ordena por fecha descendente. likes y comentados ordenan actualmente por ID descendente.", example = "recientes")
            @RequestParam(defaultValue = "recientes") String orden,
            @Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity account) {

        Long userId = account == null ? null : account.id();
        return PageView.from(claimService.getFeedWithFilters(page, size, estado, categoria, orden, userId));
    }

    @Operation(summary = "Alternar mi reacción al reclamo",
            description = "Cualquier cuenta autenticada. Agrega la reacción si todavía no existe, o la retira si ya existe.",
            tags = "Comunidad")
    @SecurityRequirement(name = BEARER)
    @ApiResponse(responseCode = "200",
            description = "Reacción actualizada",
            content = @Content)
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @PostMapping("/{id}/like")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> toggleLike(@Parameter(description = "ID del reclamo", example = "1") @PathVariable Long id, @Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity account) {
        claimService.toggleLike(id, account.id());
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Filtrar reclamos para seguimiento",
            description = "OPERADOR. Filtra por estado o categoría y permite elegir el orden.")
    @SecurityRequirement(name = BEARER)
    @ApiResponse(responseCode = "200", description = "Reclamos filtrados")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @GetMapping("/filter")
    @PreAuthorize("hasRole('OPERADOR')")
    public ResponseEntity<List<ClaimView>> filterClaims(
            @Parameter(description = "Nombre del estado.", example = "Pendiente")
            @RequestParam(required = false) String estado,
            @Parameter(description = "Nombre de la categoría.", example = "Alumbrado Público")
            @RequestParam(required = false) String categoria,
            @Parameter(description = "Propiedad del reclamo utilizada para ordenar.", example = "fechaCreacion")
            @RequestParam(defaultValue = "fechaCreacion") String sortBy,
            @Parameter(description = "asc aplica orden ascendente. Los demás valores aplican orden descendente.", example = "desc")
            @RequestParam(defaultValue = "desc") String order,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "100") int size) {

        return ResponseEntity.ok(
                claimService.filterClaims(estado, categoria, sortBy, order, page, size).stream().map(ClaimView::from).toList()
        );
    }
    @Operation(summary = "Listar comentarios de un reclamo",
            description = "Acceso público. Los comentarios se devuelven del más reciente al más antiguo.",
            tags = "Comunidad")
    @ApiResponse(responseCode = "200", description = "Comentarios del reclamo")
    @ApiResponse(responseCode = "400", ref = BAD_REQUEST)
    @GetMapping("/{id}/comments")
    public ResponseEntity<List<CommentDTO>> getCommentsFromClaim(@Parameter(description = "ID del reclamo", example = "1") @PathVariable Long id,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(commentService.getCommentsDTO(id, page, size));
    }
    @Operation(summary = "Publicar un comentario",
            description = "Cualquier cuenta autenticada. El comentario está sujeto a reglas de contenido.",
            tags = "Comunidad")
    @SecurityRequirement(name = BEARER)
    @ApiResponse(responseCode = "200", description = "Comentario publicado")
    @ApiResponse(responseCode = "400", ref = INVALID_INPUT)
    @PostMapping("/{id}/comments")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<CommentDTO> addComment(
            @Parameter(description = "ID del reclamo", example = "1") @PathVariable Long id,
            @Valid @RequestBody CommentRequestDTO dto,
            @Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity account
    ) {
        var comment = commentService.addComment(id, account.id(), dto.getTexto());

        CommentDTO response = new CommentDTO();
        response.setId(comment.getId());
        response.setTexto(comment.getTexto());
        response.setFechaCreacion(comment.getCreatedAt());
        response.setUsuarioId(comment.getUsuario().getId());
        response.setUsuarioNombre(comment.getUsuario().getNombre());

        return ResponseEntity.ok(response);
    }
    
    @Operation(summary = "Consultar estadísticas del feed",
            description = "Acceso público.",
            tags = "Feed")
    @ApiResponse(responseCode = "200",
            description = "Totales de reclamos, usuarios, comentarios y reacciones",
            useReturnTypeSchema = true,
            content = @Content(examples = @ExampleObject(value = "{\"totalClaims\":42,\"totalUsers\":15,\"totalComments\":18,\"totalLikes\":26}")))
    @GetMapping("/feed/stats")
    public ResponseEntity<Map<String, Long>> getFeedStats() {
        return ResponseEntity.ok(claimService.getFeedStats());
    }

}
