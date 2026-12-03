package dev.portfolio.tasks.security;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Set;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;

/**
 * Reads the JWT from the session cookie, only for API calls. Pages and static files never trigger token
 * checks, and sign-in, sign-up and sign-out ignore the cookie, so an expired one can never block them.
 */
class CookieTokenResolver implements BearerTokenResolver {

    private static final Set<String> IGNORED = Set.of("/api/auth/login", "/api/auth/register", "/api/auth/logout");

    private final SessionCookie sessionCookie;

    CookieTokenResolver(SessionCookie sessionCookie) {
        this.sessionCookie = sessionCookie;
    }

    @Override
    public String resolve(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (!path.startsWith("/api/") || IGNORED.contains(path)) {
            return null;
        }
        return sessionCookie.read(request).orElse(null);
    }
}
