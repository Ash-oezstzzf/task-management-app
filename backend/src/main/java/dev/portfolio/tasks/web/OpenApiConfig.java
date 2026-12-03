package dev.portfolio.tasks.web;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Describes the API for the generated OpenAPI document. The document and Swagger UI are only served
 * when API_DOCS_ENABLED=true (local development); production keeps them off.
 */
@Configuration
@OpenAPIDefinition(info = @Info(title = "Taskflow API", version = "1.0",
        description = "Task board API. Get a token from /api/auth/login, then send it as a Bearer token."))
@SecurityScheme(name = "bearer", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
class OpenApiConfig {
}
