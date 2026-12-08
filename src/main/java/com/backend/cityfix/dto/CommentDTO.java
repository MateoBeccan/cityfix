package com.backend.cityfix.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "Comentario publicado, con fecha y autor.")
public class CommentDTO {
    @Schema(example = "18")
    private Long id;
    @Schema(example = "La luminaria sigue apagada esta noche.")
    private String texto;
    @Schema(example = "2026-11-20T19:05:00")
    private LocalDateTime fechaCreacion;
    @Schema(example = "8")
    private Long usuarioId;
    @Schema(example = "Julián Soto")
    private String usuarioNombre;

    // Getters y setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTexto() { return texto; }
    public void setTexto(String texto) { this.texto = texto; }

    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public void setFechaCreacion(LocalDateTime fechaCreacion) { this.fechaCreacion = fechaCreacion; }

    public Long getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Long usuarioId) { this.usuarioId = usuarioId; }

    public String getUsuarioNombre() { return usuarioNombre; }
    public void setUsuarioNombre(String usuarioNombre) { this.usuarioNombre = usuarioNombre; }
}
