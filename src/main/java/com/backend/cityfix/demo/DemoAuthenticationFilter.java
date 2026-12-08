package com.backend.cityfix.demo;

import com.backend.cityfix.config.ApiError;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

public final class DemoAuthenticationFilter extends OncePerRequestFilter {
    public static final String AUTHORITY = "DEMO_SESSION";
    private final DemoTokens tokens;

    public DemoAuthenticationFilter(DemoTokens tokens) {
        this.tokens = tokens;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        if (authorization != null) {
            if (authorization.length() > 2048 || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
                ApiError.UNAUTHORIZED.write(response);
                return;
            }
            try {
                var authentication = UsernamePasswordAuthenticationToken.authenticated(
                        tokens.authenticate(authorization.substring(7)), null,
                        List.of(new SimpleGrantedAuthority(AUTHORITY)));
                var context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(authentication);
                SecurityContextHolder.setContext(context);
            } catch (JwtException | IllegalArgumentException exception) {
                ApiError.UNAUTHORIZED.write(response);
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
