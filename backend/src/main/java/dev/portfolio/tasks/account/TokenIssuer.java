package dev.portfolio.tasks.account;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

/**
 * Issues the short-lived, signed access token (HS256 JWT) that the API checks on every request. Each token has its
 * own id (so signing out can end just that one) and the account's session version (see SessionCheck).
 */
@Component
public class TokenIssuer {

    public static final String ISSUER = "task-api";
    public static final String ROLE_CLAIM = "role";
    public static final String EMAIL_CLAIM = "email";
    /** The account's session version when the token was issued (see SessionCheck). */
    public static final String SESSION_VERSION_CLAIM = "sv";
    public static final Duration LIFETIME = Duration.ofHours(1);

    private final JwtEncoder encoder;
    private final Clock clock;

    @Autowired
    public TokenIssuer(JwtEncoder encoder) {
        this(encoder, Clock.systemUTC());
    }

    TokenIssuer(JwtEncoder encoder, Clock clock) {
        this.encoder = encoder;
        this.clock = clock;
    }

    public IssuedToken issue(AppUser user) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .id(UUID.randomUUID().toString())
                .subject(user.getId().toString())
                .claim(EMAIL_CLAIM, user.getEmail())
                .issuedAt(now)
                .expiresAt(now.plus(LIFETIME))
                .claim(ROLE_CLAIM, user.getRole().name())
                .claim(SESSION_VERSION_CLAIM, user.getSessionVersion())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String value = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(value, now.plus(LIFETIME));
    }
}
