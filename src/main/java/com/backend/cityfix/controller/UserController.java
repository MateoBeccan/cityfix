package com.backend.cityfix.controller;

import com.backend.cityfix.config.PageLimits;
import com.backend.cityfix.dto.AccountView;
import com.backend.cityfix.dto.UpdateProfileDTO;
import com.backend.cityfix.dto.UserRequests;
import com.backend.cityfix.security.AccountIdentity;
import com.backend.cityfix.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

import static com.backend.cityfix.config.OpenApiConfig.BEARER;
import static com.backend.cityfix.config.OpenApiConfig.INVALID_INPUT;

@Tag(name = "Usuarios", description = "Administración de cuentas y consulta o actualización del perfil propio.")
@SecurityRequirement(name = BEARER)
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {
    private final UserService users;

    @Operation(summary = "Listar usuarios", description = "ADMIN.")
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<AccountView> getAll(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "100") int size) {
        return users.getAll(PageLimits.page(page, size, Sort.by("id")));
    }

    @Operation(summary = "Consultar usuario", description = "ADMIN.")
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public AccountView getById(@PathVariable Long id) {
        return users.getById(id);
    }

    @Operation(summary = "Crear usuario a partir del ID de un rol", description = "ADMIN.")
    @ApiResponse(responseCode = "400", ref = INVALID_INPUT)
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public AccountView create(@Valid @RequestBody UserRequests.Create request) {
        return users.create(request);
    }

    @Operation(summary = "Crear usuario a partir del nombre de un rol", description = "ADMIN.")
    @ApiResponse(responseCode = "400", ref = INVALID_INPUT)
    @PostMapping("/create-with-role")
    @PreAuthorize("hasRole('ADMIN')")
    public AccountView createWithRole(@Valid @RequestBody UserRequests.CreateWithRole request) {
        return users.createWithRole(request);
    }

    @Operation(summary = "Actualizar usuario", description = "ADMIN. Los campos omitidos conservan su valor.")
    @ApiResponse(responseCode = "400", ref = INVALID_INPUT)
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public AccountView update(@PathVariable Long id, @Valid @RequestBody UserRequests.Update request) {
        return users.updateUser(id, request);
    }

    @Operation(summary = "Eliminar usuario", description = "ADMIN. Devuelve conflicto si la cuenta tiene registros asociados.")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        users.delete(id);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "Consultar mi identidad y rol actual")
    @GetMapping("/me")
    public AccountView me(@Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity account) {
        return users.getById(account.id());
    }

    @Operation(summary = "Actualizar mi perfil", description = "Cualquier cuenta autenticada. La contraseña es opcional.")
    @ApiResponse(responseCode = "400", ref = INVALID_INPUT)
    @PutMapping("/update-profile")
    public AccountView updateProfile(@Valid @RequestBody UpdateProfileDTO request,
                                     @Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity account) {
        return users.updateProfile(account.id(), request);
    }
}
