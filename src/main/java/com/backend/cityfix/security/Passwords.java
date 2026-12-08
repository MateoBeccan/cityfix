package com.backend.cityfix.security;

import org.springframework.security.crypto.password.PasswordEncoder;
import java.nio.charset.StandardCharsets;

public final class Passwords {
    private Passwords() {}

    public static String encode(PasswordEncoder encoder, String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Contraseña demasiado larga");
        }
        return encoder.encode(password);
    }
}
