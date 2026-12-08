package com.backend.cityfix.security;

import com.backend.cityfix.config.ApiError;
import com.backend.cityfix.repository.UserRepository;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.dao.DataAccessException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

public class JwtAuthenticationFilter extends OncePerRequestFilter {
    private final JwtService jwtService;
    private final UserRepository users;

    public JwtAuthenticationFilter(JwtService jwtService, UserRepository users) {
        this.jwtService = jwtService;
        this.users = users;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return "POST".equals(request.getMethod())
                && List.of("/api/auth/login", "/api/auth/register").contains(request.getRequestURI().substring(request.getContextPath().length()));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        if (authorization == null) {
            chain.doFilter(request, response);
            return;
        }
        if (authorization.length() > 2048 || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            ApiError.UNAUTHORIZED.write(response);
            return;
        }

        try {
            var user = users.findById(jwtService.authenticatedUserId(authorization.substring(7))).orElse(null);
            if (user == null) {
                ApiError.UNAUTHORIZED.write(response);
                return;
            }
            var authority = new SimpleGrantedAuthority("ROLE_" + user.getRole().getNombre());
            var authentication = UsernamePasswordAuthenticationToken.authenticated(
                    new AccountIdentity(user.getId(), user.getEmail()), null, List.of(authority));
            var context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
        } catch (JwtException | IllegalArgumentException exception) {
            ApiError.UNAUTHORIZED.write(response);
            return;
        } catch (DataAccessException exception) {
            ApiError.INTERNAL_ERROR.write(response);
            return;
        }

        chain.doFilter(request, response);
    }
}
