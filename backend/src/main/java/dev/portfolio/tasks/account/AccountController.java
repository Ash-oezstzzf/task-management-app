package dev.portfolio.tasks.account;

import dev.portfolio.tasks.security.CurrentUser;
import dev.portfolio.tasks.security.SessionCookie;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in person's own account: change the password, or sign out on every device. */
@RestController
@RequestMapping("/api/account")
@SecurityRequirement(name = "session")
public class AccountController {

    private final AccountSessions sessions;
    private final PasswordBreaches breaches;
    private final SessionCookie sessionCookie;

    public AccountController(AccountSessions sessions, PasswordBreaches breaches, SessionCookie sessionCookie) {
        this.sessions = sessions;
        this.breaches = breaches;
        this.sessionCookie = sessionCookie;
    }

    /** Ends every other session and puts a fresh one on this device. */
    @PostMapping("/password")
    public SessionResponse changePassword(CurrentUser user, @Valid @RequestBody ChangePassword body,
                                          HttpServletResponse response) {
        // Checked before the transaction starts, so a slow answer never holds a database connection.
        breaches.requireUnbreached(body.newPassword());
        SignedIn signedIn = sessions.changePassword(user.id(), body);
        sessionCookie.write(response, signedIn.token().value(), TokenIssuer.LIFETIME);
        return signedIn.session();
    }

    @PostMapping("/sign-out-everywhere")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void signOutEverywhere(CurrentUser user, HttpServletResponse response) {
        sessions.signOutEverywhere(user.id());
        sessionCookie.clear(response);
    }
}
