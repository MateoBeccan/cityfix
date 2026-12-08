package com.backend.cityfix.dto;

import com.backend.cityfix.model.Category;
import com.backend.cityfix.model.Role;
import com.backend.cityfix.model.Status;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record CatalogView(Long id, String nombre, String descripcion) {
    public static CatalogView from(Category category) {
        return new CatalogView(category.getId(), category.getNombre(), category.getDescripcion());
    }

    public static CatalogView from(Status status) {
        return new CatalogView(status.getId(), status.getNombre(), null);
    }

    public static CatalogView from(Role role) {
        return new CatalogView(role.getId(), role.getNombre(), null);
    }
}
