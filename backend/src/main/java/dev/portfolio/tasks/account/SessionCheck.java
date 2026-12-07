package dev.portfolio.tasks.account;

import java.util.Optional;
import java.util.UUID;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/**
 * Runs on every request after the signature and expiry checks: the token must name an account that still exists,
 * carry that account's current session version (raised by a password change or reset and by "sign out
 * everywhere"), and must not have been ended by signing out. Two primary-key lookups per request.
 */
@Component
public class SessionCheck implements OAuth2TokenValidator<Jwt> {

    private static final OAuth2TokenValidatorResult ENDED =
            OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "The session has ended.", null));

    private final AppUserRepository users;
    private final RevokedTokenRepository revoked;

    public SessionCheck(AppUserRepository users, RevokedTokenRepository revoked) {
        this.users = users;
        this.revoked = revoked;
    }

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt) {
        Optional<UUID> userId = uuid(jwt.getSubject());
        Optional<UUID> tokenId = uuid(jwt.getId());
        Object version = jwt.getClaims().get(TokenIssuer.SESSION_VERSION_CLAIM);
        if (userId.isEmpty() || tokenId.isEmpty() || !(version instanceof Number number)) {
            return ENDED;
        }
        Optional<Integer> current = users.findSessionVersion(userId.get());
        if (current.isEmpty() || current.get() != number.intValue() || revoked.existsById(tokenId.get())) {
            return ENDED;
        }
        return OAuth2TokenValidatorResult.success();
    }

    private static Optional<UUID> uuid(String value) {
        if (value == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(value));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
