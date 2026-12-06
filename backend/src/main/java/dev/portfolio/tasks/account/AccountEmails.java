package dev.portfolio.tasks.account;

import dev.portfolio.tasks.account.CodeRequests.ResetPassword;
import dev.portfolio.tasks.account.CodeRequests.VerifyEmail;
import dev.portfolio.tasks.task.TaskRepository;
import dev.portfolio.tasks.web.AuditLog;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Confirming the email address after sign-up, and resetting a forgotten password, both with emailed codes.
 * Every answer is the same whether or not an account exists, and unknown addresses cost the same BCrypt work,
 * so neither the replies nor their timing reveal who has an account.
 */
@Service
public class AccountEmails {

    /** Sign-ups that were never confirmed are removed after this long, which frees the address again. */
    public static final Duration UNVERIFIED_LIFETIME = Duration.ofHours(24);

    private final AppUserRepository users;
    private final EmailCodeRepository codeRows;
    private final TaskRepository tasks;
    private final EmailCodes codes;
    private final PasswordEncoder passwords;
    private final TokenIssuer tokens;
    private final MeterRegistry metrics;
    private final AuditLog audit;
    private final Clock clock = Clock.systemUTC();
    private final String timingDummy;

    public AccountEmails(AppUserRepository users, EmailCodeRepository codeRows, TaskRepository tasks, EmailCodes codes,
                         PasswordEncoder passwords, TokenIssuer tokens, MeterRegistry metrics, AuditLog audit) {
        this.users = users;
        this.codeRows = codeRows;
        this.tasks = tasks;
        this.codes = codes;
        this.passwords = passwords;
        this.tokens = tokens;
        this.metrics = metrics;
        this.audit = audit;
        this.timingDummy = passwords.encode("000000");
    }

    public boolean enabled() {
        return codes.enabled();
    }

    /** The code from the sign-up email: confirms the address and signs the person in. */
    @Transactional(noRollbackFor = EmailCheckException.class)
    public SignedIn verifyEmail(VerifyEmail request) {
        requireOn();
        AppUser user = users.findByEmail(Emails.normalise(request.email())).orElse(null);
        if (user == null || user.isEmailVerified()) {
            passwords.matches(request.code(), timingDummy);
            throw EmailCheckException.expiredCode();
        }
        accept(user, CodePurpose.VERIFY_EMAIL, request.code());
        user.markEmailVerified();
        metrics.counter("taskflow.auth.registrations").increment();
        audit.event("EMAIL_VERIFIED", user.getId());
        return SignedIn.of(user, tokens.issue(user));
    }

    @Transactional
    public void resendVerification(String email) {
        requireOn();
        AppUser user = users.findByEmail(Emails.normalise(email)).orElse(null);
        if (user != null && !user.isEmailVerified()) {
            boolean sent = codes.send(user, CodePurpose.VERIFY_EMAIL);
            audit.event(sent ? "VERIFY_CODE_SENT" : "VERIFY_CODE_THROTTLED", user.getId());
        } else {
            passwords.encode("000000");
            audit.anonymous("VERIFY_CODE_NO_ACCOUNT", email);
        }
    }

    @Transactional
    public void forgotPassword(String email) {
        requireOn();
        AppUser user = users.findByEmail(Emails.normalise(email)).orElse(null);
        // Demo addresses cannot receive mail, and their passwords are never known to anyone anyway.
        if (user != null && !user.getEmail().endsWith(DemoAccounts.DOMAIN)) {
            boolean sent = codes.send(user, CodePurpose.RESET_PASSWORD);
            audit.event(sent ? "RESET_CODE_SENT" : "RESET_CODE_THROTTLED", user.getId());
        } else {
            passwords.encode("000000");
            audit.anonymous("RESET_CODE_NO_ACCOUNT", email);
        }
    }

    /** The code from the reset email plus a new password. Also confirms the address, which the code just proved. */
    @Transactional(noRollbackFor = EmailCheckException.class)
    public SignedIn resetPassword(ResetPassword request) {
        requireOn();
        AppUser user = users.findByEmail(Emails.normalise(request.email())).orElse(null);
        if (user == null) {
            passwords.matches(request.code(), timingDummy);
            throw EmailCheckException.expiredCode();
        }
        accept(user, CodePurpose.RESET_PASSWORD, request.code());
        user.changePassword(passwords.encode(request.password()));
        user.markEmailVerified();
        metrics.counter("taskflow.auth.password_resets").increment();
        audit.event("PASSWORD_RESET", user.getId());
        return SignedIn.of(user, tokens.issue(user));
    }

    /** Removes sign-ups nobody confirmed within a day. They could never sign in, so they own no tasks. */
    @Scheduled(fixedDelayString = "PT1H", initialDelayString = "PT15M")
    @Transactional
    public int removeUnverified() {
        List<AppUser> stale = users.findByEmailVerifiedFalseAndCreatedAtBefore(clock.instant().minus(UNVERIFIED_LIFETIME));
        if (stale.isEmpty()) {
            return 0;
        }
        List<UUID> ids = stale.stream().map(AppUser::getId).toList();
        codeRows.deleteByUserIdIn(ids);
        tasks.deleteByOwnerIdIn(ids);
        users.deleteAll(stale);
        return stale.size();
    }

    private void accept(AppUser user, CodePurpose purpose, String code) {
        switch (codes.check(user, purpose, code)) {
            case ACCEPTED -> { }
            case WRONG -> {
                audit.event("CODE_WRONG", user.getId());
                throw EmailCheckException.wrongCode();
            }
            case EXPIRED -> {
                audit.event("CODE_EXPIRED", user.getId());
                throw EmailCheckException.expiredCode();
            }
        }
    }

    private void requireOn() {
        if (!codes.enabled()) {
            throw EmailCheckException.off();
        }
    }
}
