package dev.portfolio.tasks.security;

import java.util.UUID;

/** The signed-in user as API code sees it, taken from the verified session token. */
public record CurrentUser(UUID id, String email, boolean admin) {

    /** Owners may change their own things; admins may change anything. */
    public boolean mayChange(UUID ownerId) {
        return admin || id.equals(ownerId);
    }
}
