package dev.portfolio.tasks.account;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "app_users")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    /** BCrypt hash; the plain password is never stored. */
    @Column(nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "app_role", nullable = false, length = 20)
    private AppRole role = AppRole.USER;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    @Column(nullable = false)
    private int failedLogins;

    private Instant lockedUntil;

    /** False until the owner types the code we emailed them (only when email codes are on). */
    @Column(nullable = false)
    private boolean emailVerified;

    /** Copied into every session token; raising it ends every session issued before (see SessionCheck). */
    @Column(nullable = false)
    private int sessionVersion;

    protected AppUser() {
        // for JPA
    }

    public AppUser(String email, String passwordHash) {
        this.email = Emails.normalise(email);
        this.passwordHash = passwordHash;
    }

    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public AppRole getRole() { return role; }
    public Instant getCreatedAt() { return createdAt; }
    public boolean isEmailVerified() { return emailVerified; }
    public int getSessionVersion() { return sessionVersion; }

    void markEmailVerified() {
        emailVerified = true;
    }

    /**
     * A new password also lifts a lockout (the owner just proved who they are) and ends every existing session,
     * so whoever knew the old password, or held a stolen session, is signed out.
     */
    void changePassword(String newHash) {
        passwordHash = newHash;
        failedLogins = 0;
        lockedUntil = null;
        endAllSessions();
    }

    /** Ends every session issued so far, on every device. */
    void endAllSessions() {
        sessionVersion++;
    }

    public boolean isLocked(Instant now) {
        return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /** Counts a wrong password; returns true when this failure locks the account. */
    boolean recordFailedLogin(Instant now, int threshold, java.time.Duration lockFor) {
        failedLogins++;
        if (failedLogins >= threshold) {
            failedLogins = 0;
            lockedUntil = now.plus(lockFor);
            return true;
        }
        return false;
    }

    void recordSuccessfulLogin() {
        failedLogins = 0;
        lockedUntil = null;
    }
}
