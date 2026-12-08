package com.backend.cityfix.dto;

import com.backend.cityfix.model.User;

public record AccountView(Long id, String nombre, String email, CatalogView role) {
    public static AccountView from(User user) {
        return new AccountView(user.getId(), user.getNombre(), user.getEmail(), CatalogView.from(user.getRole()));
    }
}
