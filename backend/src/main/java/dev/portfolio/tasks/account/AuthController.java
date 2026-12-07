package dev.portfolio.tasks.account;

import dev.portfolio.tasks.security.SessionCookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import dev.portfolio.tasks.account.CodeRequests.PendingVerification;
import dev.portfolio.tasks.account.CodeRequests.ResetPassword;
import dev.portfolio.tasks.account.CodeRequests.SendCode;
import dev.portfolio.tasks.account.CodeRequests.VerifyEmail;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Sign-up (with an emailed code when a mail provider is configured), sign-in, password reset, the current
 * session and sign-out. The token is set as an HttpOnly cookie and never
 * appears in a response body.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService auth;
    private final SessionCookie sessionCookie;
    private final HumanCheck humanCheck;
    private final DemoAccounts demoAccounts;
    private final AccountEmails accountEmails;
    private final AccountSessions sessions;
    private final PasswordBreaches breaches;
    private final JwtDecoder jwtDecoder;

    public AuthController(AuthService auth, SessionCookie sessionCookie, HumanCheck humanCheck, DemoAccounts demoAccounts,
                          AccountEmails accountEmails, AccountSessions sessions, PasswordBreaches breaches, JwtDecoder jwtDecoder) {
        this.jwtDecoder = jwtDecoder;
        this.auth = auth;
        this.sessions = sessions;
        this.breaches = breaches;
        this.accountEmails = accountEmails;
        this.demoAccounts = demoAccounts;
        this.sessionCookie = sessionCookie;
        this.humanCheck = humanCheck;
    }

    /**
     * What the sign-in page needs to know: the public Turnstile site key (null when the human check is off) and
     * whether email codes (sign-up confirmation, "Forgot password?") are on.
     */
    @GetMapping("/human-check")
    public AuthOptions options() {
        return new AuthOptions(humanCheck.siteKey(), accountEmails.enabled());
    }

    /** 201 and signed in; or 202 when the account first needs the code we just emailed. */
    @PostMapping("/register")
    public ResponseEntity<Object> register(@Valid @RequestBody Credentials credentials, HttpServletRequest request,
                                           HttpServletResponse response) {
        // Before the transaction starts, so a slow answer never holds a database connection.
        breaches.requireUnbreached(credentials.password());
        // With server.forward-headers-strategy=native this is the real client IP behind the trusted proxy.
        return auth.register(credentials, request.getRemoteAddr())
                .<ResponseEntity<Object>>map(signedIn -> ResponseEntity.status(HttpStatus.CREATED).body(start(signedIn, response)))
                .orElseGet(() -> ResponseEntity.accepted().body(PendingVerification.of(Emails.normalise(credentials.email()))));
    }

    @PostMapping("/verify-email")
    public SessionResponse verifyEmail(@Valid @RequestBody VerifyEmail body, HttpServletResponse response) {
        return start(accountEmails.verifyEmail(body), response);
    }

    /** Always 202: the answer never says whether the address has an account waiting for confirmation. */
    @PostMapping("/verify-email/resend")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void resendVerification(@Valid @RequestBody SendCode body) {
        accountEmails.resendVerification(body.email());
    }

    /** Always 202: the answer never says whether the address has an account. */
    @PostMapping("/password/forgot")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void forgotPassword(@Valid @RequestBody SendCode body) {
        accountEmails.forgotPassword(body.email());
    }

    @PostMapping("/password/reset")
    public SessionResponse resetPassword(@Valid @RequestBody ResetPassword body, HttpServletResponse response) {
        breaches.requireUnbreached(body.password());
        return start(accountEmails.resetPassword(body), response);
    }

    /** "Try the demo": signs the visitor in to a fresh throwaway account (see DemoAccounts). */
    @PostMapping("/demo")
    @ResponseStatus(HttpStatus.CREATED)
    public SessionResponse demo(HttpServletResponse response) {
        return start(demoAccounts.create(), response);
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

    /**
     * Ends this session on the server too, so a copied cookie stops working at once, not when it expires. The
     * security filter skips this path (a stale cookie must never block signing out), so the token is checked here
     * and simply ignored when it is no longer valid.
     */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        sessionCookie.read(request).ifPresent(value -> {
            try {
                sessions.signOut(jwtDecoder.decode(value));
            } catch (JwtException alreadyInvalid) {
                // Expired, ended or tampered with: there is nothing left to end.
            }
        });
        sessionCookie.clear(response);
    }

    public record AuthOptions(String siteKey, boolean emailCodes) {
    }

    private SessionResponse start(SignedIn signedIn, HttpServletResponse response) {
        sessionCookie.write(response, signedIn.token().value(), TokenIssuer.LIFETIME);
        return signedIn.session();
    }
}
