package dev.portfolio.tasks.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * The current one-time code for one account and purpose. Only a BCrypt hash is stored. The row is kept
 * between codes so the send limits (one a minute, five an hour) survive a new code.
 */
@Entity
@Table(name = "email_codes", uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "purpose"}))
public class EmailCode {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CodePurpose purpose;

    @Column(nullable = false, length = 100)
    private String codeHash;

    @Column(nullable = false)
    private Instant sentAt;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private int attempts;

    @Column(nullable = false)
    private Instant windowStartedAt;

    @Column(nullable = false)
    private int sendsInWindow;

    protected EmailCode() {
        // for JPA
    }

    EmailCode(UUID userId, CodePurpose purpose) {
        this.userId = userId;
        this.purpose = purpose;
    }

    String getCodeHash() { return codeHash; }

    /** At most one code a minute and five an hour, so nobody can flood an inbox or our daily email quota. */
    boolean maySend(Instant now, Duration gap, int perHour) {
        if (sentAt == null) {
            return true;
        }
        if (now.isBefore(sentAt.plus(gap))) {
            return false;
        }
        return now.isAfter(windowStartedAt.plus(Duration.ofHours(1))) || sendsInWindow < perHour;
    }

    /** Replaces any earlier code: only the newest one works. */
    void renew(String hash, Instant now, Duration lifetime) {
        if (windowStartedAt == null || now.isAfter(windowStartedAt.plus(Duration.ofHours(1)))) {
            windowStartedAt = now;
            sendsInWindow = 0;
        }
        sendsInWindow++;
        codeHash = hash;
        sentAt = now;
        expiresAt = now.plus(lifetime);
        attempts = 0;
    }

    boolean usable(Instant now, int maxAttempts) {
        return now.isBefore(expiresAt) && attempts < maxAttempts;
    }

    void recordWrongAttempt() {
        attempts++;
    }

    /** A code works once. The row stays so the hourly send limit still counts it. */
    void consume() {
        expiresAt = sentAt;
    }
}
