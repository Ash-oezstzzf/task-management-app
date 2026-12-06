package dev.portfolio.tasks.account;

import dev.portfolio.tasks.web.ApiException;
import org.springframework.http.HttpStatus;

/** Problems with an email address or a typed code, each with its own reason for the browser app. */
public class EmailCheckException extends ApiException {

    private EmailCheckException(HttpStatus status, String message, String reason) {
        super(status, message, reason);
    }

    static EmailCheckException disposable() {
        return new EmailCheckException(HttpStatus.BAD_REQUEST,
                "Use a permanent email address, not a throwaway inbox.", "EMAIL_DISPOSABLE");
    }

    static EmailCheckException noMail() {
        return new EmailCheckException(HttpStatus.BAD_REQUEST,
                "That email domain does not accept mail. Check the address for typos.", "EMAIL_NO_MAIL");
    }

    /** Only after the right password, so it never tells a stranger that an account exists. */
    static EmailCheckException notVerified() {
        return new EmailCheckException(HttpStatus.FORBIDDEN,
                "Confirm your email address first. We have sent you a code.", "EMAIL_NOT_VERIFIED");
    }

    static EmailCheckException wrongCode() {
        return new EmailCheckException(HttpStatus.BAD_REQUEST, "That code is not right. Check it and try again.", "CODE_WRONG");
    }

    /** Also used when there is no such account, so a code form never reveals which addresses have one. */
    static EmailCheckException expiredCode() {
        return new EmailCheckException(HttpStatus.BAD_REQUEST, "That code has expired or was used up. Ask for a new one.",
                "CODE_EXPIRED");
    }

    static EmailCheckException off() {
        return new EmailCheckException(HttpStatus.NOT_FOUND, "Email codes are not available here.", "EMAIL_CODES_OFF");
    }
}
