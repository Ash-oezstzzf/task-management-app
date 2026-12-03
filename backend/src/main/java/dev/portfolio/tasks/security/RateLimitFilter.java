package dev.portfolio.tasks.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Fixed one-minute window per client IP, with a tighter budget for the sign-in endpoints.
 * In memory, so it protects one instance; a shared store would be needed when scaling out.
 */
class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MILLIS = 60_000;
    private static final int MAX_TRACKED_CLIENTS = 10_000;

    private record Window(long startedAt, int count) {
    }

    private final int authLimit;
    private final int apiLimit;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    RateLimitFilter(int authLimit, int apiLimit) {
        this.authLimit = authLimit;
        this.apiLimit = apiLimit;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        boolean auth = request.getRequestURI().startsWith("/api/auth/");
        String key = request.getRemoteAddr() + (auth ? ":auth" : ":api");
        long now = System.currentTimeMillis();

        Window window = windows.compute(key, (k, current) -> current == null || now - current.startedAt() > WINDOW_MILLIS
                ? new Window(now, 1)
                : new Window(current.startedAt(), current.count() + 1));
        if (windows.size() > MAX_TRACKED_CLIENTS) {
            windows.entrySet().removeIf(entry -> now - entry.getValue().startedAt() > 2 * WINDOW_MILLIS);
        }

        if (window.count() > (auth ? authLimit : apiLimit)) {
            response.setStatus(429);
            response.setHeader("Retry-After", "60");
            JsonErrors.write(response, "Too many requests. Try again shortly.");
            return;
        }
        chain.doFilter(request, response);
    }
}
