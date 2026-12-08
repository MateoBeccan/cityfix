package com.backend.cityfix.dto;

import com.backend.cityfix.model.Claim;
import com.backend.cityfix.model.ClaimHistory;
import com.backend.cityfix.model.User;
import java.time.LocalDateTime;

public record ClaimView(Long id, Long version, String titulo, String descripcion, String ubicacion,
                        String imagenUrl, LocalDateTime fechaCreacion, Author usuario,
                        CatalogView categoria, CatalogView estado) {
    public static ClaimView from(Claim claim) {
        return new ClaimView(claim.getId(), claim.getVersion(), claim.getTitulo(), claim.getDescripcion(),
                claim.getUbicacion(), claim.getImagenUrl(), claim.getFechaCreacion(), Author.from(claim.getUsuario()),
                CatalogView.from(claim.getCategoria()), CatalogView.from(claim.getEstado()));
    }

    public record Author(Long id, String nombre) {
        private static Author from(User user) {
            return user == null ? null : new Author(user.getId(), user.getNombre());
        }
    }

    public record History(Long id, CatalogView status, Author changedBy, String description, LocalDateTime changedAt) {
        public static History from(ClaimHistory history) {
            return new History(history.getId(), CatalogView.from(history.getStatus()), Author.from(history.getChangedBy()),
                    history.getDescription(), history.getChangedAt());
        }
    }
}
