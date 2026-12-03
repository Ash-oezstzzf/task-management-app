package dev.portfolio.tasks.account;

import java.time.Instant;

/** What the browser app may know about the signed-in user. Deliberately contains no token. */
public record SessionResponse(String email, AppRole role, Instant expiresAt) {
}
