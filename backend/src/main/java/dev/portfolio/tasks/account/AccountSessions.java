package dev.portfolio.tasks.account;

import dev.portfolio.tasks.web.AuditLog;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ending sessions before their token expires, and changing the password while signed in. Signing out ends this
 * session only; "sign out everywhere" and any password change end all of them (see {@link SessionCheck}).
 */
@Service
public class AccountSessions {

    private final AppUserRepository users;
    private final RevokedTokenRepository revoked;
    private final PasswordEncoder passwords;
    private final TokenIssuer tokens;
    private final MeterRegistry metrics;
    private final AuditLog audit;
    private final int lockoutThreshold;
    private final Duration lockoutDuration;
    private final Clock clock = Clock.systemUTC();

    public AccountSessions(AppUserRepository users, RevokedTokenRepository revoked, PasswordEncoder passwords,
                           TokenIssuer tokens, MeterRegistry metrics, AuditLog audit,
                           @Value("${LOGIN_LOCKOUT_THRESHOLD:5}") int lockoutThreshold,
                           @Value("${LOGIN_LOCKOUT_MINUTES:15}") int lockoutMinutes) {
        this.users = users;
        this.revoked = revoked;
        this.passwords = passwords;
        this.tokens = tokens;
        this.metrics = metrics;
        this.audit = audit;
        this.lockoutThreshold = lockoutThreshold;
        this.lockoutDuration = Duration.ofMinutes(lockoutMinutes);
    }

    /** Ends the session this token belongs to, so a copy of the cookie stops working too. */
    @Transactional
    public void signOut(Jwt token) {
        UUID tokenId = UUID.fromString(token.getId());
        Instant expiresAt = token.getExpiresAt() == null ? clock.instant().plus(TokenIssuer.LIFETIME) : token.getExpiresAt();
        if (!revoked.existsById(tokenId)) {
            revoked.save(new RevokedToken(tokenId, expiresAt));
        }
        audit.event("LOGOUT", UUID.fromString(token.getSubject()));
    }

    @Transactional
    public void signOutEverywhere(UUID userId) {
        AppUser user = users.findById(userId).orElseThrow(InvalidCredentialsException::new);
        user.endAllSessions();
        audit.event("LOGOUT_EVERYWHERE", userId);
    }

    /**
     * Checks the current password (wrong guesses count towards the same lockout as sign-in), stores the new one,
     * ends every other session and returns a fresh one for this device.
     */
    @Transactional(noRollbackFor = PasswordException.class)
    public SignedIn changePassword(UUID userId, ChangePassword request) {
        AppUser user = users.findById(userId).orElseThrow(InvalidCredentialsException::new);
        Instant now = clock.instant();
        boolean matches = passwords.matches(request.currentPassword(), user.getPasswordHash());
        if (user.isLocked(now) || !matches) {
            if (!user.isLocked(now) && user.recordFailedLogin(now, lockoutThreshold, lockoutDuration)) {
                metrics.counter("taskflow.auth.lockouts").increment();
                audit.event("ACCOUNT_LOCKED", userId);
            }
            audit.event("PASSWORD_CHANGE_FAILED", userId);
            throw PasswordException.currentWrong();
        }
        user.changePassword(passwords.encode(request.newPassword()));
        metrics.counter("taskflow.auth.password_changes").increment();
        audit.event("PASSWORD_CHANGED", userId);
        return SignedIn.of(user, tokens.issue(user));
    }

    /** Ended tokens only matter until they would have expired anyway. */
    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT20M")
    @Transactional
    public int removeExpiredRevocations() {
        return revoked.deleteExpired(clock.instant());
    }
}
