package dev.portfolio.tasks.account;

import dev.portfolio.tasks.web.ApiException;
import org.springframework.http.HttpStatus;

/** One message for an unknown email and a wrong password, so accounts cannot be discovered. */
public class InvalidCredentialsException extends ApiException {

    public InvalidCredentialsException() {
        super(HttpStatus.UNAUTHORIZED, "Email or password is incorrect");
    }
}
