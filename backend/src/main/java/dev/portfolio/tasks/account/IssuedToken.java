package dev.portfolio.tasks.account;

import java.time.Instant;

/** A signed token and when it expires. The value only ever leaves the server inside the HttpOnly cookie. */
public record IssuedToken(String value, Instant expiresAt) {
}
