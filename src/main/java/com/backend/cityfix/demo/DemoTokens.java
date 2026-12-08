package com.backend.cityfix.demo;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Component
@Profile("demo")
public class DemoTokens {
    private static final String ISSUER = "cityfix-demo";
    private static final String AUDIENCE = "cityfix-demo-api";
    private final SecretKey key;
    private final JwtParser parser;

    DemoTokens(DemoSettings settings) {
        key = Keys.hmacShaKeyFor(settings.secret().getBytes(StandardCharsets.UTF_8));
        parser = Jwts.parser().verifyWith(key).requireIssuer(ISSUER).requireAudience(AUDIENCE).build();
    }

    String issue(UUID sessionId, UUID generation, Instant now, Instant expiresAt) {
        return Jwts.builder().issuer(ISSUER).audience().add(AUDIENCE).and()
                .subject(sessionId.toString()).id(generation.toString())
                .issuedAt(Date.from(now)).expiration(Date.from(expiresAt)).signWith(key).compact();
    }

    Principal authenticate(String token) {
        var claims = parser.parseSignedClaims(token).getPayload();
        if (claims.getSubject() == null || claims.getId() == null || claims.getExpiration() == null) {
            throw new MalformedJwtException("Token de demostración incompleto");
        }
        return new Principal(UUID.fromString(claims.getSubject()), UUID.fromString(claims.getId()),
                claims.getExpiration().toInstant());
    }

    record Principal(UUID id, UUID generation, Instant tokenExpiresAt) {}
}
