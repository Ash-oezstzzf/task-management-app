package dev.portfolio.tasks.account;

/** Result of a successful sign-in or sign-up: the token for the cookie and the session for the response body. */
public record SignedIn(IssuedToken token, SessionResponse session) {

    static SignedIn of(AppUser user, IssuedToken token) {
        return new SignedIn(token, new SessionResponse(user.getEmail(), user.getRole(), token.expiresAt()));
    }
}
