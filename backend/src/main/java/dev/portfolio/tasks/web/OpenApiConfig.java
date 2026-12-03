package dev.portfolio.tasks.web;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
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
        description = "Task board API. Sign in with /api/auth/login: the session is an HttpOnly cookie, and requests that change data must send the XSRF-TOKEN cookie value in the X-XSRF-TOKEN header."))
@SecurityScheme(name = "session", type = SecuritySchemeType.APIKEY, in = SecuritySchemeIn.COOKIE, paramName = "__Host-taskflow-session")
class OpenApiConfig {
}
