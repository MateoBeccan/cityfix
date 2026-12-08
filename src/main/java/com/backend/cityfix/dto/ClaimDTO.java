package com.backend.cityfix.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

@Schema(description = "Resumen de un reclamo, con contadores de participación.")
public class ClaimDTO {

    @Schema(example = "42")
    private Long id;
    private Long version;

    public Long getVersion() { return version; }
    public void setVersion(Long version) { this.version = version; }
    @Schema(example = "Luminaria fuera de servicio")
    private String titulo;
    @Schema(example = "La luminaria de la esquina está apagada desde hace tres noches.")
    private String descripcion;
    @Schema(example = "Av. San Martín 450")
    private String ubicacion;
    @Schema(example = "https://example.com/evidencia.jpg")
    private String imagenUrl;
    @Schema(example = "2026-11-20T18:30:00Z")
    private Instant fechaCreacion;
    @Schema(example = "7")
    private Long usuarioId;
    @Schema(example = "Lucía Pérez")
    private String usuarioNombre;
    @Schema(example = "Alumbrado Público")
    private String categoria;
    @Schema(example = "Pendiente")
    private String estado;
    @Schema(example = "3")
    private long likes;
    @Schema(example = "1")
    private long comentarios;
    @Schema(description = "Indica si la cuenta que hizo la consulta reaccionó al reclamo. Para consultas anónimas vale false.", example = "false")
    private boolean likedByUser;

    // Getters y Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }

    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }

    public String getUbicacion() { return ubicacion; }
    public void setUbicacion(String ubicacion) { this.ubicacion = ubicacion; }

    public String getImagenUrl() { return imagenUrl; }
    public void setImagenUrl(String imagenUrl) { this.imagenUrl = imagenUrl; }

    public Instant getFechaCreacion() { return fechaCreacion; }
    public void setFechaCreacion(Instant fechaCreacion) { this.fechaCreacion = fechaCreacion; }

    public Long getUsuarioId() { return usuarioId; }
    public void setUsuarioId(Long usuarioId) { this.usuarioId = usuarioId; }

    public String getUsuarioNombre() { return usuarioNombre; }
    public void setUsuarioNombre(String usuarioNombre) { this.usuarioNombre = usuarioNombre; }

    public String getCategoria() { return categoria; }
    public void setCategoria(String categoria) { this.categoria = categoria; }

    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }

    public long getLikes() { return likes; }
    public void setLikes(long likes) { this.likes = likes; }

    public long getComentarios() { return comentarios; }
    public void setComentarios(long comentarios) { this.comentarios = comentarios; }

    public boolean isLikedByUser() { return likedByUser; }
    public void setLikedByUser(boolean likedByUser) { this.likedByUser = likedByUser; }
}
