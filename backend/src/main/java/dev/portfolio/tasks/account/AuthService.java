package dev.portfolio.tasks.account;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder passwords;
    private final TokenIssuer tokens;
    private final MeterRegistry metrics;
    /** Compared against when the email is unknown, so both failure paths take about as long. */
    private final String unknownUserHash;

    public AuthService(AppUserRepository users, PasswordEncoder passwords, TokenIssuer tokens, MeterRegistry metrics) {
        this.users = users;
        this.passwords = passwords;
        this.tokens = tokens;
        this.metrics = metrics;
        this.unknownUserHash = passwords.encode("timing-equaliser-not-a-real-password");
    }

    @Transactional
    public TokenResponse register(Credentials credentials) {
        String email = Emails.normalise(credentials.email());
        if (users.existsByEmail(email)) {
            throw new AccountExistsException();
        }
        AppUser user = users.save(new AppUser(email, passwords.encode(credentials.password())));
        metrics.counter("taskflow.auth.registrations").increment();
        return new TokenResponse(tokens.issue(user));
    }

    @Transactional(readOnly = true)
    public TokenResponse login(Credentials credentials) {
        AppUser user = users.findByEmail(Emails.normalise(credentials.email())).orElse(null);
        String hash = user == null ? unknownUserHash : user.getPasswordHash();
        boolean matches = passwords.matches(credentials.password(), hash);
        if (user == null || !matches) {
            metrics.counter("taskflow.auth.logins", "outcome", "failure").increment();
            throw new InvalidCredentialsException();
        }
        metrics.counter("taskflow.auth.logins", "outcome", "success").increment();
        return new TokenResponse(tokens.issue(user));
    }
}
