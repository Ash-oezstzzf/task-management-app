package dev.portfolio.tasks.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A session token ended by signing out, kept until the moment it would have expired on its own. */
@Entity
@Table(name = "revoked_tokens")
public class RevokedToken {

    @Id
    @Column(name = "token_id")
    private UUID tokenId;

    @Column(nullable = false)
    private Instant expiresAt;

    protected RevokedToken() {
        // for JPA
    }

    RevokedToken(UUID tokenId, Instant expiresAt) {
        this.tokenId = tokenId;
        this.expiresAt = expiresAt;
    }
}
