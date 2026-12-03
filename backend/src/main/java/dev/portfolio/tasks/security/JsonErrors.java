package dev.portfolio.tasks.security;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

/** Short JSON bodies for security failures, matching the API's {"error": "..."} format. */
final class JsonErrors {

    private JsonErrors() {
    }

    /** Also drops the session cookie, so a stale or tampered one is not sent again. */
    static AuthenticationEntryPoint unauthorized(SessionCookie sessionCookie) {
        return (request, response, exception) -> {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            if (sessionCookie.read(request).isPresent()) {
                sessionCookie.clear(response);
            }
            write(response, "Sign in is required.");
        };
    }

    static AccessDeniedHandler forbidden() {
        return (request, response, exception) -> {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            write(response, "You do not have access to this action.");
        };
    }

    /** Messages are fixed strings defined in this package, so no escaping is needed. */
    static void write(HttpServletResponse response, String message) throws IOException {
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"error\":\"" + message + "\"}");
    }
}
