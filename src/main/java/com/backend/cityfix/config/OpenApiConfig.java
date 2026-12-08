package com.backend.cityfix.config;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MapSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.tags.Tag;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Arrays;
import java.util.Map;

@Configuration
public class OpenApiConfig {

    public static final String BEARER = "bearerAuth";
    public static final String BAD_REQUEST = "#/components/responses/BadRequest";
    public static final String INVALID_INPUT = "#/components/responses/InvalidInput";
    public static final String SERVER_ERROR = "#/components/responses/ServerError";

    @Bean
    public OpenAPI cityFixOpenAPI() {
        var components = new Components()
                .addSecuritySchemes(BEARER, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Pegá únicamente el valor de token. Swagger agrega el prefijo Bearer."));

        return new OpenAPI().components(components)
                .addTagsItem(new Tag().name("Feed").description("Feed público y estadísticas de participación."))
                .addTagsItem(new Tag().name("Comunidad").description("Comentarios y reacciones en reclamos."))
                .info(new Info()
                        .title("CityFix API")
                        .version("1.0")
                        .description("""
                                API REST para registrar, consultar y gestionar reclamos urbanos.

                                **Autenticación.** Iniciá sesión con `POST /api/auth/login`, copiá el valor de `token`
                                y pegalo en **Authorize** para probar las operaciones protegidas.

                                **Roles.** CIUDADANO gestiona sus reclamos, OPERADOR gestiona su seguimiento
                                y ADMIN administra la plataforma. Cada operación indica el acceso que exige.
                                """));
    }

    @Bean
    public OpenApiCustomizer cityFixResponseComponents() {
        return api -> api.getComponents()
                .addResponses("BadRequest", jsonError("Solicitud inválida o rechazada por la API",
                        ApiError.INVALID_INPUT))
                .addResponses("InvalidInput", validationError())
                .addResponses("ServerError", jsonError("Error interno del servidor",
                        ApiError.INTERNAL_ERROR))
                .addResponses("Unauthorized", jsonError("JWT ausente, inválido o vencido", ApiError.UNAUTHORIZED))
                .addResponses("Forbidden", jsonError("Permisos insuficientes", ApiError.FORBIDDEN))
                .addResponses("RateLimited", jsonError("Se superó el límite de solicitudes", ApiError.RATE_LIMITED)
                        .addHeaderObject("Retry-After", new io.swagger.v3.oas.models.headers.Header()
                                .description("Segundos hasta admitir otra solicitud")
                                .schema(new io.swagger.v3.oas.models.media.IntegerSchema())));
    }

    @Bean
    public OperationCustomizer cityFixOperationCustomizer() {
        return (operation, handlerMethod) -> {
            var documentation = handlerMethod.getMethodAnnotation(Operation.class);
            if (documentation != null && documentation.tags().length > 0) {
                operation.setTags(Arrays.asList(documentation.tags()));
            }
            if ("getPublicFeed".equals(operation.getOperationId())) {
                operation.addSecurityItem(new SecurityRequirement());
            }
            operation.getResponses().addApiResponse("429", responseRef("RateLimited"));
            if (operation.getSecurity() != null && !operation.getSecurity().isEmpty()
                    && operation.getSecurity().stream().noneMatch(Map::isEmpty)) {
                operation.getResponses().addApiResponse("401", responseRef("Unauthorized"));
                operation.getResponses().addApiResponse("403", responseRef("Forbidden"));
            }
            return operation;
        };
    }

    private ApiResponse responseRef(String name) {
        return new ApiResponse().$ref("#/components/responses/" + name);
    }

    private ApiResponse jsonError(String description, ApiError error) {
        return new ApiResponse().description(description)
                .content(errorContent(errorSchema(), "Error", error.response().getBody()));
    }

    private ApiResponse validationError() {
        var validation = errorSchema()
                .addProperty("details", new MapSchema().additionalProperties(new StringSchema()))
                .addRequiredItem("details");
        var schema = new Schema<>().addOneOfItem(errorSchema().additionalProperties(false)).addOneOfItem(validation);
        var content = errorContent(schema, "Validación de campos", Map.of(
                "code", "INVALID_INPUT", "error", "Datos de entrada inválidos",
                "details", Map.of("titulo", "El título es obligatorio")));
        content.get("application/json").addExamples("Regla de negocio",
                new Example().value(Map.of("code", "INVALID_INPUT", "error", "Datos de entrada inválidos")));
        return new ApiResponse().description("Validación de campos o datos de la solicitud rechazados")
                .content(content);
    }

    private Schema<?> errorSchema() {
        return new ObjectSchema().addProperty("code", new StringSchema()).addRequiredItem("code")
                .addProperty("error", new StringSchema()).addRequiredItem("error");
    }

    private Content errorContent(Schema<?> schema, String exampleName, Object example) {
        return new Content().addMediaType("application/json", new MediaType().schema(schema)
                .addExamples(exampleName, new Example().value(example)));
    }
}
