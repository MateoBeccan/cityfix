package com.backend.cityfix.security;

import com.backend.cityfix.config.ApiError;
import com.backend.cityfix.config.ApiRequestLimitsFilter;
import com.backend.cityfix.demo.DemoAuthenticationFilter;
import com.backend.cityfix.demo.DemoTokens;
import com.backend.cityfix.repository.UserRepository;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.DefaultCorsProcessor;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpResponse;
import java.io.IOException;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;
import org.springframework.web.filter.OncePerRequestFilter;

import java.net.URI;
import java.util.Arrays;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, CorsConfigurationSource corsConfigurationSource,
                                            ObjectProvider<JwtService> jwt, ObjectProvider<DemoTokens> demoTokens,
                                            UserRepository users, Environment environment) throws Exception {
        boolean demo = environment.acceptsProfiles(Profiles.of("demo"));
        boolean documentation = environment.acceptsProfiles(Profiles.of("(local | test) & !prod & !demo"));
        OncePerRequestFilter authentication = demo
                ? new DemoAuthenticationFilter(demoTokens.getObject())
                : new JwtAuthenticationFilter(jwt.getObject(), users);
        String[] documentationPaths = {"/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs", "/v3/api-docs/**", "/v3/api-docs.yaml"};
        CorsFilter corsFilter = new CorsFilter(corsConfigurationSource);
        corsFilter.setCorsProcessor(new DefaultCorsProcessor() {
            @Override
            protected void rejectRequest(ServerHttpResponse response) throws IOException {
                ApiError.FORBIDDEN.write(((ServletServerHttpResponse) response).getServletResponse());
            }
        });
        return http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.disable())
                .addFilterAt(corsFilter, CorsFilter.class)
                .requestCache(cache -> cache.disable())
                .logout(logout -> logout.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, exception) -> ApiError.UNAUTHORIZED.write(response))
                        .accessDeniedHandler((request, response, exception) -> ApiError.FORBIDDEN.write(response)))
                .authorizeHttpRequests(auth -> {
                    auth.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                            .requestMatchers(HttpMethod.GET, "/actuator/health/liveness",
                                    "/actuator/health/readiness").permitAll()
                            .requestMatchers("/actuator", "/actuator/**").denyAll()
                            .requestMatchers(HttpMethod.GET, "/api/demo/config").permitAll();
                    if (demo) {
                        auth.requestMatchers(HttpMethod.GET, "/api/demo/community").permitAll()
                                .requestMatchers(HttpMethod.POST, "/api/demo/sessions").permitAll()
                                .requestMatchers("/api/demo/**").hasAuthority(DemoAuthenticationFilter.AUTHORITY)
                                .anyRequest().denyAll();
                        return;
                    }
                    if (documentation) {
                        auth.requestMatchers(HttpMethod.GET, documentationPaths).permitAll();
                    }
                    auth.requestMatchers(documentationPaths).denyAll()
                            .requestMatchers("/api/demo/**").denyAll()
                            .requestMatchers("/api/auth/init").denyAll()
                            .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/register").permitAll()
                            .requestMatchers(HttpMethod.GET, "/api/claims/feed", "/api/claims/feed/stats",
                                    "/api/claims/*/comments").permitAll()
                            .anyRequest().authenticated();
                })
                .addFilterAfter(new ApiRequestLimitsFilter(), CorsFilter.class)
                .addFilterBefore(authentication, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(@Value("${cityfix.cors.allowed-origins:}") String configured,
                                                    Environment environment) {
        boolean production = environment.acceptsProfiles(Profiles.of("prod"));
        if (production) {
            for (String property : List.of("spring.datasource.url", "spring.datasource.username", "spring.datasource.password")) {
                if (environment.getRequiredProperty(property).isBlank()) {
                    throw new IllegalStateException("Falta configuración de producción: " + property);
                }
            }
        }
        List<String> origins = Arrays.stream(configured.split(","))
                .map(String::strip).filter(origin -> !origin.isEmpty())
                .map(origin -> validateOrigin(origin, production)).toList();
        if (production && origins.isEmpty()) {
            throw new IllegalStateException("Configurá orígenes CORS explícitos para producción");
        }
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(origins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        config.setExposedHeaders(List.of("Retry-After", "X-Request-Id"));
        config.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    private String validateOrigin(String origin, boolean production) {
        URI uri = URI.create(origin);
        if (uri.getHost() == null || uri.getUserInfo() != null || uri.getQuery() != null
                || uri.getFragment() != null || !uri.getPath().isEmpty()
                || !("https".equals(uri.getScheme()) || (!production && "http".equals(uri.getScheme())))) {
            throw new IllegalStateException("Origen CORS inválido");
        }
        String host = uri.getHost().toLowerCase(java.util.Locale.ROOT);
        if (production && (host.equals("localhost") || host.endsWith(".localhost")
                || host.matches("[0-9.]+") || host.contains(":"))) {
            throw new IllegalStateException("Configurá un dominio HTTPS para producción");
        }
        return origin;
    }

    @Bean
    DaoAuthenticationProvider authenticationProvider(CustomUserDetailsService users, PasswordEncoder passwords) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(users);
        provider.setPasswordEncoder(passwords);
        return provider;
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
