package dev.portfolio.tasks.account;

import dev.portfolio.tasks.web.AuditLog;
import dev.portfolio.tasks.web.FailedLoginAlarm;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sign-up and sign-in. Defences: BCrypt hashes, one answer for every failure (no account discovery), equal
 * timing for unknown emails, temporary lockout after repeated wrong passwords, a honeypot and an optional
 * Cloudflare Turnstile check against sign-up bots,
 * and an audit trail of every attempt. When a mail provider is configured, new accounts must also confirm their
 * email address with an emailed code (see {@link AccountEmails}) and throwaway or mail-less domains are refused.
 */
@Service
public class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder passwords;
    private final TokenIssuer tokens;
    private final MeterRegistry metrics;
    private final AuditLog audit;
    private final FailedLoginAlarm alarm;
    private final HumanCheck humanCheck;
    private final EmailCodes codes;
    private final EmailDomains domains;
    private final int lockoutThreshold;
    private final Duration lockoutDuration;
    private final Clock clock = Clock.systemUTC();
    /** Compared against when the email is unknown, so both failure paths take about as long. */
    private final String unknownUserHash;

    public AuthService(AppUserRepository users, PasswordEncoder passwords, TokenIssuer tokens, MeterRegistry metrics,
                       AuditLog audit, FailedLoginAlarm alarm, HumanCheck humanCheck, EmailCodes codes, EmailDomains domains,
                       @Value("${LOGIN_LOCKOUT_THRESHOLD:5}") int lockoutThreshold,
                       @Value("${LOGIN_LOCKOUT_MINUTES:15}") int lockoutMinutes) {
        this.users = users;
        this.passwords = passwords;
        this.tokens = tokens;
        this.metrics = metrics;
        this.audit = audit;
        this.alarm = alarm;
        this.humanCheck = humanCheck;
        this.codes = codes;
        this.domains = domains;
        this.lockoutThreshold = lockoutThreshold;
        this.lockoutDuration = Duration.ofMinutes(lockoutMinutes);
        this.unknownUserHash = passwords.encode("timing-equaliser-not-a-real-password");
    }

    /**
     * Creates the account. Returns the signed-in session, or empty when the account now waits for the code we
     * emailed (email codes on).
     */
    @Transactional
    public Optional<SignedIn> register(Credentials credentials, String clientIp) {
        if (credentials.looksAutomated()) {
            audit.anonymous("SIGNUP_REJECTED_BOT", credentials.email());
            throw new RejectedSignupException();
        }
        if (!humanCheck.passes(credentials.captchaToken(), clientIp)) {
            audit.anonymous("SIGNUP_REJECTED_HUMAN_CHECK", credentials.email());
            throw new HumanCheckFailedException();
        }
        String email = Emails.normalise(credentials.email());
        boolean confirm = codes.enabled();
        if (domains.disposable(email)) {
            audit.anonymous("SIGNUP_REJECTED_DISPOSABLE", email);
            throw EmailCheckException.disposable();
        }
        AppUser existing = users.findByEmail(email).orElse(null);
        if (existing != null) {
            if (confirm && !existing.isEmailVerified()) {
                // Signed up before but never typed the code: take the new password and send a fresh code.
                // Harmless if someone else did this: the account stays unusable without the owner's inbox.
                existing.changePassword(passwords.encode(credentials.password()));
                codes.send(existing, CodePurpose.VERIFY_EMAIL);
                audit.event("SIGNUP_REPEATED_UNVERIFIED", existing.getId());
                return Optional.empty();
            }
            audit.anonymous("SIGNUP_REJECTED_EXISTS", email);
            throw new AccountExistsException();
        }
        if (confirm && !domains.acceptsMail(email)) {
            audit.anonymous("SIGNUP_REJECTED_NO_MAIL", email);
            throw EmailCheckException.noMail();
        }
        AppUser user = new AppUser(email, passwords.encode(credentials.password()));
        if (!confirm) {
            user.markEmailVerified();
        }
        user = users.save(user);
        if (confirm) {
            codes.send(user, CodePurpose.VERIFY_EMAIL);
            audit.event("SIGNUP_PENDING_EMAIL", user.getId());
            return Optional.empty();
        }
        metrics.counter("taskflow.auth.registrations").increment();
        audit.event("SIGNUP", user.getId());
        return Optional.of(SignedIn.of(user, tokens.issue(user)));
    }

    /** Failure counters and fresh codes must be saved even though the attempt ends with an exception. */
    @Transactional(noRollbackFor = {InvalidCredentialsException.class, EmailCheckException.class})
    public SignedIn login(Credentials credentials) {
        AppUser user = users.findByEmail(Emails.normalise(credentials.email())).orElse(null);
        boolean matches = passwords.matches(credentials.password(), user == null ? unknownUserHash : user.getPasswordHash());
        Instant now = clock.instant();

        if (user == null) {
            fail();
            audit.anonymous("LOGIN_FAILED", credentials.email());
            throw new InvalidCredentialsException();
        }
        if (user.isLocked(now)) {
            fail();
            audit.event("LOGIN_BLOCKED_LOCKED", user.getId());
            throw new InvalidCredentialsException();
        }
        if (!matches) {
            fail();
            audit.event("LOGIN_FAILED", user.getId());
            if (user.recordFailedLogin(now, lockoutThreshold, lockoutDuration)) {
                metrics.counter("taskflow.auth.lockouts").increment();
                audit.event("ACCOUNT_LOCKED", user.getId());
            }
            throw new InvalidCredentialsException();
        }
        user.recordSuccessfulLogin();
        if (!user.isEmailVerified() && codes.enabled()) {
            // The right password, so telling them about the pending code reveals nothing to a stranger.
            codes.send(user, CodePurpose.VERIFY_EMAIL);
            audit.event("LOGIN_BLOCKED_UNVERIFIED", user.getId());
            throw EmailCheckException.notVerified();
        }
        metrics.counter("taskflow.auth.logins", "outcome", "success").increment();
        audit.event("LOGIN_SUCCEEDED", user.getId());
        return SignedIn.of(user, tokens.issue(user));
    }

    private void fail() {
        metrics.counter("taskflow.auth.logins", "outcome", "failure").increment();
        alarm.record();
    }
}
