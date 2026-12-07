package dev.portfolio.tasks.account;

import dev.portfolio.tasks.web.ApiException;
import org.springframework.http.HttpStatus;

/** A new password that may not be used, or a wrong current password, each with its own reason for the browser app. */
public class PasswordException extends ApiException {

    private PasswordException(String message, String reason) {
        super(HttpStatus.BAD_REQUEST, message, reason);
    }

    static PasswordException breached() {
        return new PasswordException("This password has appeared in a data breach. Choose a different one.",
                "PASSWORD_BREACHED");
    }

    static PasswordException currentWrong() {
        return new PasswordException("Your current password is not right.", "CURRENT_PASSWORD_WRONG");
    }
}
