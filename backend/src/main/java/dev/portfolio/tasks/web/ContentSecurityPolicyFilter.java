package dev.portfolio.tasks.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.security.SecureRandom;
import dev.portfolio.tasks.account.HumanCheck;
import java.util.Base64;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Sends a strict Content-Security-Policy on every response. Scripts and stylesheets may only come from this
 * origin; the only inline styles allowed are the ones Angular creates for its components, which carry a nonce
 * that is new for every page load (see {@link IndexPageController}). No 'unsafe-inline' anywhere. When the
 * Turnstile human check is on, its script and frame from challenges.cloudflare.com are allowed as well.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class ContentSecurityPolicyFilter extends OncePerRequestFilter {

    public static final String NONCE_ATTRIBUTE = ContentSecurityPolicyFilter.class.getName() + ".nonce";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String TURNSTILE = "https://challenges.cloudflare.com";

    private final String scriptSources;
    private final String frameSources;

    public ContentSecurityPolicyFilter(HumanCheck humanCheck) {
        this.scriptSources = humanCheck.enabled() ? "'self' " + TURNSTILE : "'self'";
        this.frameSources = humanCheck.enabled() ? TURNSTILE : "'none'";
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        String nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        request.setAttribute(NONCE_ATTRIBUTE, nonce);
        response.setHeader("Content-Security-Policy", String.join("; ",
                "default-src 'self'",
                "script-src " + scriptSources,
                "style-src 'self' 'nonce-" + nonce + "'",
                "img-src 'self' data:",
                "font-src 'self'",
                "connect-src 'self'",
                "frame-src " + frameSources,
                "object-src 'none'",
                "base-uri 'self'",
                "form-action 'self'",
                "frame-ancestors 'none'"));
        chain.doFilter(request, response);
    }
}
