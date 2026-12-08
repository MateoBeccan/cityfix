package com.backend.cityfix.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

@Service
@Profile("!demo")
public class JwtService {
    private final SecretKey key;
    private final JwtParser parser;
    private final String issuer;
    private final String audience;
    private final long expirationMs;

    public JwtService(@Value("${jwt.secret}") String secret,
                      @Value("${jwt.issuer}") String issuer,
                      @Value("${jwt.audience}") String audience,
                      @Value("${jwt.expiration-ms}") long expirationMs) {
        if (secret.isBlank() || issuer.isBlank() || audience.isBlank() || expirationMs < 1000) {
            throw new IllegalStateException("Configuración JWT inválida");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.issuer = issuer;
        this.audience = audience;
        this.expirationMs = expirationMs;
        this.parser = Jwts.parser().verifyWith(key).requireIssuer(issuer).requireAudience(audience).build();
    }

    public String generateToken(Long userId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(userId.toString())
                .issuer(issuer)
                .audience().add(audience).and()
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(expirationMs)))
                .signWith(key)
                .compact();
    }

    public long authenticatedUserId(String token) {
        Claims claims = parser.parseSignedClaims(token).getPayload();
        if (claims.getSubject() == null || claims.getExpiration() == null) {
            throw new MalformedJwtException("Faltan atributos obligatorios");
        }
        long userId = Long.parseLong(claims.getSubject());
        if (userId <= 0) {
            throw new MalformedJwtException("Identidad inválida");
        }
        return userId;
    }
}
