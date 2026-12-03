package dev.portfolio.tasks.account;

import java.util.Locale;

final class Emails {

    private Emails() {
    }

    /** Accounts are matched case-insensitively and without surrounding spaces. */
    static String normalise(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }
}
