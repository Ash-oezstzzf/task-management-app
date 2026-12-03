package dev.portfolio.tasks.account;

import java.time.Instant;
import java.util.UUID;

/** An account as the admin list shows it: no password hash. */
public record AccountSummary(UUID id, String email, AppRole role, Instant createdAt) {

    static AccountSummary from(AppUser user) {
        return new AccountSummary(user.getId(), user.getEmail(), user.getRole(), user.getCreatedAt());
    }
}
