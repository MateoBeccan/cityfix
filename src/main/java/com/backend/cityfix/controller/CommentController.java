package com.backend.cityfix.controller;

import com.backend.cityfix.dto.CommentDTO;
import com.backend.cityfix.dto.CommentRequestDTO;
import com.backend.cityfix.security.AccountIdentity;
import com.backend.cityfix.service.CommentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import static com.backend.cityfix.config.OpenApiConfig.BEARER;

@RestController
@RequestMapping("/api/comments")
@RequiredArgsConstructor
@Tag(name = "Comunidad")
@SecurityRequirement(name = BEARER)
public class CommentController {
    private final CommentService comments;

    @Operation(summary = "Editar comentario propio o moderar como ADMIN")
    @PutMapping("/{id}")
    public CommentDTO update(@PathVariable Long id, @Valid @RequestBody CommentRequestDTO request,
                             @Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity user) {
        return CommentService.toDto(comments.updateComment(id, user.id(), request.getTexto()));
    }

    @Operation(summary = "Eliminar comentario propio o moderar como ADMIN")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id,
                                       @Parameter(hidden = true) @AuthenticationPrincipal AccountIdentity user) {
        comments.deleteComment(id, user.id());
        return ResponseEntity.noContent().build();
    }
}
