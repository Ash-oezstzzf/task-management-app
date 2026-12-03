package dev.portfolio.tasks.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * The session token travels in an HttpOnly cookie, so page scripts (and any injected script) cannot read it.
 * Secure + SameSite=Strict + the __Host- prefix keep it on HTTPS, on this exact host, and off cross-site requests.
 * SESSION_COOKIE_SECURE=false is only for plain-HTTP test setups, where the prefix is dropped too.
 */
@Component
public class SessionCookie {

    private final boolean secure;
    private final String name;

    public SessionCookie(@Value("${SESSION_COOKIE_SECURE:true}") boolean secure) {
        this.secure = secure;
        this.name = secure ? "__Host-taskflow-session" : "taskflow-session";
    }

    public String name() {
        return name;
    }

    public void write(HttpServletResponse response, String token, Duration lifetime) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie(token, lifetime).toString());
    }

    public void clear(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString());
    }

    public Optional<String> read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        return cookies == null ? Optional.empty() : Arrays.stream(cookies)
                .filter(cookie -> name.equals(cookie.getName()) && !cookie.getValue().isBlank())
                .map(Cookie::getValue)
                .findFirst();
    }

    private ResponseCookie cookie(String value, Duration lifetime) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path("/")
                .maxAge(lifetime)
                .build();
    }
}
