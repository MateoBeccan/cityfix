package com.backend.cityfix;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(locations = "classpath:application-test.properties")
@AutoConfigureMockMvc
class CityfixApplicationTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Flyway flyway;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void contextLoads() {
    }

    @Test
    void servesSwaggerAndDocumentsOnlySupportedOperations() throws Exception {
        mvc.perform(get("/swagger-ui.html"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/swagger-ui/index.html"));
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Swagger UI")));
        mvc.perform(get("/v3/api-docs/swagger-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("/v3/api-docs"));
        mvc.perform(get("/v3/api-docs.yaml")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("CityFix API"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.paths['/api/auth/init']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/users'].post").exists())
                .andExpect(jsonPath("$.paths['/error']").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/auth/register'].post.security").doesNotExist())
                .andExpect(jsonPath("$.paths['/api/claims/feed'].get.tags[0]").value("Feed"))
                .andExpect(jsonPath("$.paths['/api/claims/feed'].get.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/claims/feed'].get.security[1]").isEmpty())
                .andExpect(jsonPath("$.paths['/api/roles'].get.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/notifications'].get.responses['403']").exists())
                .andExpect(jsonPath("$.paths['/api/claims'].post.responses['200'].content['application/json'].schema").exists())
                .andExpect(jsonPath("$.components.schemas.ClaimRequestDTO.required").isArray());
        mvc.perform(get("/v3/api-docs").header("Accept-Language", "es-AR,es;q=0.9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("CityFix API"))
                .andExpect(jsonPath("$.components.responses.InvalidInput").exists());
    }

    @Test
    void docsArePublicAndBusinessRoutesEnforceJwtAndRoles() throws Exception {
        mvc.perform(get("/api/claims/feed")).andExpect(status().isOk());
        mvc.perform(get("/api/categories")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/init")).andExpect(status().isUnauthorized());

        String email = "ciudadano-" + UUID.randomUUID() + "@example.com";
        register(email);
        mvc.perform(registration(email.toUpperCase(Locale.ROOT))).andExpect(status().isConflict());
        String bearer = login(email.toUpperCase(Locale.ROOT));

        mvc.perform(get("/api/categories").header("Authorization", bearer)).andExpect(status().isOk());
        mvc.perform(get("/api/roles").header("Authorization", bearer)).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/init").header("Authorization", bearer)).andExpect(status().isForbidden());
        mvc.perform(put("/api/users/update-profile")
                        .header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Lucía Pérez","email":"%s"}
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.password").doesNotExist());

        mvc.perform(post("/api/claims").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.titulo").exists());
    }

    @Test
    void migratesAllTablesAndDoesNotReseed() {
        assertThat(jdbc.queryForObject("SELECT version()", String.class)).startsWith("PostgreSQL");
        assertThat(jdbc.queryForList("""
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = current_schema() AND table_type = 'BASE TABLE'
                """, String.class)).contains("roles", "usuarios", "categorias", "estados",
                "reclamos", "claim_history", "comentarios", "likes", "notification", "flyway_schema_history");
        assertThat(jdbc.queryForList("SELECT nombre FROM roles", String.class))
                .contains("ADMIN", "OPERADOR", "CIUDADANO");
        assertThat(jdbc.queryForList("SELECT nombre FROM estados", String.class))
                .contains("Pendiente", "En Proceso", "Resuelto", "Rechazado");
        assertThat(jdbc.queryForList("SELECT nombre FROM categorias", String.class))
                .contains("Alumbrado Público", "Baches y Pavimento", "Limpieza Urbana",
                        "Espacios Verdes", "Señalización", "Otros");

        String catalogCounts = """
                SELECT (SELECT count(*) FROM roles) AS roles, (SELECT count(*) FROM estados) AS estados,
                       (SELECT count(*) FROM categorias) AS categorias,
                       (SELECT count(*) FROM flyway_schema_history) AS migrations
                """;
        var before = jdbc.queryForMap(catalogCounts);
        assertThat(flyway.migrate().migrationsExecuted).isZero();
        assertThat(jdbc.queryForMap(catalogCounts)).isEqualTo(before);
    }

    @Test
    void persistsClaimsAndCommunityActivityWithTheFrontendContract() throws Exception {
        String owner = register("titular-" + UUID.randomUUID() + "@example.com");
        String operatorEmail = "operador-" + UUID.randomUUID() + "@example.com";
        jdbc.update("""
                INSERT INTO usuarios (nombre, email, password, id_rol)
                SELECT 'Operador de prueba', ?, ?, id_rol FROM roles WHERE nombre = 'OPERADOR'
                """, operatorEmail, passwordEncoder.encode("Ciudad2026"));
        String operator = login(operatorEmail);
        String category = "Categoría " + UUID.randomUUID();
        String categoryFilter = category.replace("Categoría", "CATEGORIA");
        Long categoryId = jdbc.queryForObject(
                "INSERT INTO categorias (nombre) VALUES (?) RETURNING id_categoria", Long.class, category);

        long first = createClaim(owner, categoryId);
        long second = createClaim(owner, categoryId);
        mvc.perform(put("/api/claims/{id}", first).header("Authorization", owner)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"titulo":"Luminaria reparada","descripcion":"Se verificó un problema en la vía.",
                                 "version":0}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titulo").value("Luminaria reparada"));
        mvc.perform(get("/api/claims/my-claims").header("Authorization", owner))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));

        for (int page = 0; page < 2; page++) {
            mvc.perform(get("/api/claims/feed").param("categoria", categoryFilter)
                            .param("size", "1").param("page", Integer.toString(page)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalElements").value(2))
                    .andExpect(jsonPath("$.totalPages").value(2))
                    .andExpect(jsonPath("$.content[0].id").value(page == 0 ? second : first))
                    .andExpect(jsonPath("$.content[0].fechaCreacion").isString());
        }
        mvc.perform(get("/api/claims/filter").header("Authorization", operator)
                        .param("categoria", categoryFilter))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));

        mvc.perform(put("/api/claims/{id}/status", first).header("Authorization", operator)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"estadoNombre":"en proceso","descripcion":"Se derivó al equipo técnico.","version":1}
                                """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.estado.nombre").value("En Proceso"));
        mvc.perform(get("/api/claims/{id}/history", first).header("Authorization", owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].description").value("Se derivó al equipo técnico."))
                .andExpect(jsonPath("$[0].status.nombre").value("En Proceso"))
                .andExpect(jsonPath("$[0].changedAt").isString());

        String comment = "Se revisó la zona. ".repeat(25).trim();
        mvc.perform(post("/api/claims/{id}/comments", first).header("Authorization", operator)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("texto", comment))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.texto").value(comment));
        mvc.perform(get("/api/claims/{id}/comments", first)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].usuarioNombre").value("Operador de prueba"));

        mvc.perform(post("/api/claims/{id}/like", first).header("Authorization", operator))
                .andExpect(status().isOk());
        mvc.perform(get("/api/claims/feed").header("Authorization", operator)
                        .param("estado", "EN PROCESO").param("categoria", categoryFilter))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(first))
                .andExpect(jsonPath("$.content[0].likes").value(1))
                .andExpect(jsonPath("$.content[0].likedByUser").value(true))
                .andExpect(jsonPath("$.content[0].comentarios").value(1));
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO likes (id_usuario, id_reclamo, fecha_creacion)
                SELECT id_usuario, id_reclamo, fecha_creacion FROM likes WHERE id_reclamo = ?
                """, first)).isInstanceOf(DataIntegrityViolationException.class);
        mvc.perform(post("/api/claims/{id}/like", first).header("Authorization", operator))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT count(*) FROM likes WHERE id_reclamo = ?", Long.class, first))
                .isZero();

        mvc.perform(get("/api/notifications/paged").header("Authorization", owner).param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].reclamoId").value(first))
                .andExpect(jsonPath("$.content[0].leido").value(false))
                .andExpect(jsonPath("$.content[1].tipo").value("COMENTARIO"))
                .andExpect(jsonPath("$.content[1].mensaje").value(containsString(comment)));
        mvc.perform(post("/api/notifications/mark-all-read").header("Authorization", owner))
                .andExpect(status().isOk());
        mvc.perform(get("/api/notifications/unread-count").header("Authorization", owner))
                .andExpect(status().isOk()).andExpect(content().string("0"));

        assertThatThrownBy(() -> jdbc.update("DELETE FROM reclamos WHERE id_reclamo = ?", first))
                .isInstanceOf(DataIntegrityViolationException.class);
        mvc.perform(delete("/api/claims/{id}", first).param("version", "2").header("Authorization", owner))
                .andExpect(status().isOk());
        mvc.perform(get("/api/claims/{id}", first).header("Authorization", operator))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/claims/{id}", second).param("version", "0").header("Authorization", owner))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsInvalidReferencesAndCatalogDuplicates() {
        assertThatThrownBy(() -> jdbc.update("INSERT INTO estados (nombre) VALUES ('péndiente')"))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO comentarios (id_usuario, id_reclamo, texto) VALUES (-1, -1, 'Comentario')
                """)).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO notification (titulo, mensaje, tipo, usuario_id, fecha)
                VALUES ('Prueba', 'Mensaje', 'DESCONOCIDO', -1, CURRENT_TIMESTAMP)
                """)).isInstanceOf(DataIntegrityViolationException.class);
    }

    private long createClaim(String bearer, Long categoryId) throws Exception {
        MvcResult result = mvc.perform(post("/api/claims").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"titulo":"Luminaria apagada","descripcion":"La luminaria no funciona en la esquina.",
                                 "ubicacion":"San Martín 450","categoriaId":%d}
                                """.formatted(categoryId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado.nombre").value("Pendiente"))
                .andExpect(jsonPath("$.usuario.password").doesNotExist())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsByteArray()).get("id").asLong();
    }

    private MockHttpServletRequestBuilder registration(String email) {
        return post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"nombre":"Lucía Pérez","email":"%s","password":"Ciudad2026"}
                """.formatted(email));
    }

    private String register(String email) throws Exception {
        return bearer(mvc.perform(registration(email))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.token").isString()).andReturn());
    }

    private String login(String email) throws Exception {
        return bearer(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                {"email":"%s","password":"Ciudad2026"}
                """.formatted(email)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.token").isString()).andReturn());
    }

    private String bearer(MvcResult result) throws Exception {
        return "Bearer " + json.readTree(result.getResponse().getContentAsByteArray()).get("token").asText();
    }
}
