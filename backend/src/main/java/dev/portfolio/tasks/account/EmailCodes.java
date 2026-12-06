package dev.portfolio.tasks.account;

import dev.portfolio.tasks.mail.Mailer;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Six-digit one-time codes sent by email. A code works for ten minutes, for one purpose, and for five guesses;
 * a new one replaces the old. Callers run inside a transaction.
 */
@Component
public class EmailCodes {

    public static final Duration LIFETIME = Duration.ofMinutes(10);
    public static final Duration RESEND_GAP = Duration.ofSeconds(60);
    public static final int MAX_ATTEMPTS = 5;
    public static final int MAX_SENDS_PER_HOUR = 5;

    enum Check { ACCEPTED, WRONG, EXPIRED }

    private static final SecureRandom RANDOM = new SecureRandom();

    private final EmailCodeRepository codes;
    private final PasswordEncoder hashes;
    private final Mailer mailer;
    private final Clock clock = Clock.systemUTC();

    public EmailCodes(EmailCodeRepository codes, PasswordEncoder hashes, Mailer mailer) {
        this.codes = codes;
        this.hashes = hashes;
        this.mailer = mailer;
    }

    /** Email codes need a mail provider; without one, sign-up works as it did before they existed. */
    public boolean enabled() {
        return mailer.enabled();
    }

    /** Mails a fresh code. Returns false, sending nothing, when the send limits say wait. */
    boolean send(AppUser user, CodePurpose purpose) {
        Instant now = clock.instant();
        EmailCode row = codes.findByUserIdAndPurpose(user.getId(), purpose).orElseGet(() -> new EmailCode(user.getId(), purpose));
        if (!row.maySend(now, RESEND_GAP, MAX_SENDS_PER_HOUR)) {
            return false;
        }
        String code = "%06d".formatted(RANDOM.nextInt(1_000_000));
        row.renew(hashes.encode(code), now, LIFETIME);
        codes.save(row);
        mailer.send(CodeMessages.code(user.getEmail(), purpose, code, LIFETIME));
        return true;
    }

    /** Checks a typed code. A right code is used up; a wrong one costs one of the five guesses. */
    Check check(AppUser user, CodePurpose purpose, String code) {
        EmailCode row = codes.findByUserIdAndPurpose(user.getId(), purpose).orElse(null);
        Instant now = clock.instant();
        if (row == null || !row.usable(now, MAX_ATTEMPTS)) {
            return Check.EXPIRED;
        }
        if (hashes.matches(code, row.getCodeHash())) {
            row.consume();
            return Check.ACCEPTED;
        }
        row.recordWrongAttempt();
        return row.usable(now, MAX_ATTEMPTS) ? Check.WRONG : Check.EXPIRED;
    }
}
