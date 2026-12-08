package com.backend.cityfix.security;

import org.springframework.context.annotation.Profile;

import com.backend.cityfix.model.User;
import com.backend.cityfix.repository.RoleRepository;
import com.backend.cityfix.repository.UserRepository;
import com.backend.cityfix.security.model.AuthRequest;
import com.backend.cityfix.security.model.AuthResponse;
import com.backend.cityfix.security.model.RegisterRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("!demo")
@RequiredArgsConstructor
public class AuthService {
    private final UserRepository users;
    private final RoleRepository roles;
    private final PasswordEncoder passwords;
    private final JwtService jwt;
    private final AuthenticationManager authenticationManager;

    @Transactional
    public AuthResponse registerCitizen(RegisterRequest request) {
        var role = roles.findByNombre("CIUDADANO").orElseThrow(IllegalStateException::new);
        var user = users.save(User.builder()
                .nombre(request.getNombre().strip())
                .email(request.getEmail())
                .password(Passwords.encode(passwords, request.getPassword()))
                .role(role)
                .build());
        return new AuthResponse(jwt.generateToken(user.getId()));
    }

    public AuthResponse login(AuthRequest request) {
        var authenticated = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.getEmail(), request.getPassword()));
        var account = (CustomUserDetailsService.LoginAccount) authenticated.getPrincipal();
        return new AuthResponse(jwt.generateToken(account.id()));
    }
}
