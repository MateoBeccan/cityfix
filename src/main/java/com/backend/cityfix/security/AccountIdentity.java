package com.backend.cityfix.security;

import java.security.Principal;

public record AccountIdentity(Long id, String email) implements Principal {
    @Override
    public String getName() {
        return email;
    }
}
