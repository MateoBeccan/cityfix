package com.backend.cityfix.service;

import com.backend.cityfix.model.*;
import com.backend.cityfix.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import com.backend.cityfix.dto.CommentDTO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class CommentService {

    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final ClaimRepository claimRepository;
    private final NotificationService notificationService;

    // 🚫 Palabras prohibidas
    private static final List<String> PALABRAS_PROHIBIDAS = List.of(
            "puta", "mierda", "boludo", "imbecil",
            "www.", "http", "https", "sex", "porno"
    );

    // ---------------------------------------------------------
    // 🛡 Validación anti-spam
    // ---------------------------------------------------------
    private void validarComentarioSeguro(String texto) {

        if (texto == null || texto.trim().isEmpty())
            throw new IllegalArgumentException("El comentario no puede estar vacío.");

        texto = texto.trim();

        if (texto.length() < 3)
            throw new IllegalArgumentException("El comentario es demasiado corto.");

        if (texto.length() > 500)
            throw new IllegalArgumentException("El comentario supera el máximo permitido (500 caracteres).");

        String lower = texto.toLowerCase();

        for (String p : PALABRAS_PROHIBIDAS) {
            if (lower.contains(p))
                throw new IllegalArgumentException("El comentario contiene lenguaje inapropiado.");
        }

        // Evitar repeticiones "holaaaaaa"
        if (texto.matches(".*(.)\\1{4,}.*"))
            throw new IllegalArgumentException("El comentario contiene caracteres repetidos en exceso.");

        // Evitar texto sin letras
        if (texto.matches("^[^a-zA-Z0-9áéíóúÁÉÍÓÚ]+$"))
            throw new IllegalArgumentException("El comentario debe contener palabras reales.");
    }

    // ---------------------------------------------------------
    // ✏ Crear comentario
    // ---------------------------------------------------------
    @Transactional
    public Comment addComment(Long claimId, Long userId, String texto) {

        validarComentarioSeguro(texto);

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        Claim claim = claimRepository.findById(claimId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        Comment comment = Comment.builder()
                .usuario(user)
                .reclamo(claim)
                .texto(texto.trim())
                .build();

        Comment saved = commentRepository.save(comment);
        
        // Notificar al dueño del reclamo (si no es el mismo usuario)
        if (!claim.getUsuario().getId().equals(user.getId())) {
            notificationService.notifyNewComment(user, claim, texto.trim());
        }
        
        return saved;
    }

    // ---------------------------------------------------------
    // ✏ Editar comentario
    // ---------------------------------------------------------
    @Transactional
    public Comment updateComment(Long commentId, Long userId, String nuevoTexto) {

        validarComentarioSeguro(nuevoTexto);

        Comment c = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        User editor = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        boolean esAutor = c.getUsuario().getId().equals(userId);
        boolean esAdmin = editor.getRole().getNombre().equalsIgnoreCase("ADMIN");

        if (!esAutor && !esAdmin)
            throw new org.springframework.security.access.AccessDeniedException("Comentario ajeno");

        c.setTexto(nuevoTexto.trim());
        c.setUpdatedAt();

        return commentRepository.save(c);
    }

    // ---------------------------------------------------------
    // 🗑 Eliminar comentario
    // ---------------------------------------------------------
    @Transactional
    public void deleteComment(Long commentId, Long userId) {

        Comment c = commentRepository.findById(commentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        boolean esAutor = c.getUsuario().getId().equals(userId);
        boolean esAdmin = user.getRole().getNombre().equalsIgnoreCase("ADMIN");

        if (!esAutor && !esAdmin)
            throw new org.springframework.security.access.AccessDeniedException("Comentario ajeno");

        commentRepository.delete(c);
    }

    // ---------------------------------------------------------
    // 📌 Obtener comentarios
    // ---------------------------------------------------------
    public List<com.backend.cityfix.dto.CommentDTO> getCommentsDTO(Long claimId, int page, int size) {

        Claim claim = claimRepository.findById(claimId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        return commentRepository.findByReclamoOrderByCreatedAtDescIdDesc(claim, com.backend.cityfix.config.PageLimits.page(page, size, org.springframework.data.domain.Sort.unsorted()))
                .stream()
                .map(CommentService::toDto)
                .toList();
    }

    public static CommentDTO toDto(Comment comment) {
        var dto = new CommentDTO();
        dto.setId(comment.getId());
        dto.setTexto(comment.getTexto());
        dto.setFechaCreacion(comment.getCreatedAt());
        dto.setUsuarioId(comment.getUsuario().getId());
        dto.setUsuarioNombre(comment.getUsuario().getNombre());
        return dto;
    }
}
