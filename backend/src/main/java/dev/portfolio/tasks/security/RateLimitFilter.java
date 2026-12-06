package dev.portfolio.tasks.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Fixed-window limits per client IP: a tight one for sign-in, a looser one for the rest of the API, and an
 * hourly cap on new accounts against sign-up bots, and an hourly cap on requests that send an email code (on
 * top of the per-account limits in EmailCodes), which protects inboxes and the mail provider's daily quota. The client IP comes from the trusted proxy's
 * X-Forwarded-For (server.forward-headers-strategy=native), never from a header the client could fake.
 * In memory, so it protects one instance; scaling out would need a shared store such as Redis.
 */
class RateLimitFilter extends OncePerRequestFilter {

    private static final int MAX_TRACKED_KEYS = 10_000;

    record Limit(String name, int max, Duration window) {
    }

    private record Window(long startedAt, int count) {
    }

    private final Limit auth;
    private final Limit api;
    private final Limit signup;
    private final Limit mail;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    RateLimitFilter(int authPerMinute, int apiPerMinute, int signupsPerHour, int mailsPerHour) {
        this.mail = new Limit("mail", mailsPerHour, Duration.ofHours(1));
        this.auth = new Limit("auth", authPerMinute, Duration.ofMinutes(1));
        this.api = new Limit("api", apiPerMinute, Duration.ofMinutes(1));
        this.signup = new Limit("signup", signupsPerHour, Duration.ofHours(1));
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        String client = request.getRemoteAddr();
        // The sign-up form's site-key lookup is not a credential attempt, so it does not use the sign-in budget.
        boolean credentials = path.startsWith("/api/auth/") && !path.equals("/api/auth/human-check");
        boolean allowed = credentials ? hit(client, auth) : hit(client, api);
        if (allowed && "POST".equals(request.getMethod()) && (path.equals("/api/auth/register") || path.equals("/api/auth/demo"))) {
            allowed = hit(client, signup);
        }
        if (allowed && "POST".equals(request.getMethod())
                && (path.equals("/api/auth/verify-email/resend") || path.equals("/api/auth/password/forgot"))) {
            allowed = hit(client, mail);
        }
        if (!allowed) {
            response.setStatus(429);
            response.setHeader("Retry-After", "60");
            JsonErrors.write(response, "Too many requests. Try again shortly.");
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean hit(String client, Limit limit) {
        long now = System.currentTimeMillis();
        long window = limit.window().toMillis();
        Window current = windows.compute(client + ":" + limit.name(), (key, previous) ->
                previous == null || now - previous.startedAt() > window
                        ? new Window(now, 1)
                        : new Window(previous.startedAt(), previous.count() + 1));
        if (windows.size() > MAX_TRACKED_KEYS) {
            windows.entrySet().removeIf(entry -> now - entry.getValue().startedAt() > Duration.ofHours(2).toMillis());
        }
        return current.count() <= limit.max();
    }
}
