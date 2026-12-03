package dev.portfolio.tasks.account;

import dev.portfolio.tasks.security.SessionCookie;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Sign-up, sign-in, the current session and sign-out. The token is set as an HttpOnly cookie and never
 * appears in a response body.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;
    private final SessionCookie sessionCookie;

    public AuthController(AuthService auth, SessionCookie sessionCookie) {
        this.auth = auth;
        this.sessionCookie = sessionCookie;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public SessionResponse register(@Valid @RequestBody Credentials credentials, HttpServletResponse response) {
        return start(auth.register(credentials), response);
    }

    @PostMapping("/login")
    public SessionResponse login(@Valid @RequestBody Credentials credentials, HttpServletResponse response) {
        return start(auth.login(credentials), response);
    }

    /** 200 with the session when signed in, 204 when not (a stale cookie gets a 401 and is cleared). */
    @GetMapping("/session")
    public ResponseEntity<SessionResponse> session(@AuthenticationPrincipal Jwt jwt) {
        if (jwt == null) {
            return ResponseEntity.noContent().build();
        }
        AppRole role = AppRole.valueOf(jwt.getClaimAsString(TokenIssuer.ROLE_CLAIM));
        return ResponseEntity.ok(new SessionResponse(jwt.getClaimAsString(TokenIssuer.EMAIL_CLAIM), role, jwt.getExpiresAt()));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletResponse response) {
        sessionCookie.clear(response);
    }

    private SessionResponse start(SignedIn signedIn, HttpServletResponse response) {
        sessionCookie.write(response, signedIn.token().value(), TokenIssuer.LIFETIME);
        return signedIn.session();
    }
}
