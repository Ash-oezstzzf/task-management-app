package dev.portfolio.tasks.account;

import dev.portfolio.tasks.web.ApiException;
import org.springframework.http.HttpStatus;

/** A sign-up that looks automated. Answered like any invalid form, so it reveals nothing. */
public class RejectedSignupException extends ApiException {

    public RejectedSignupException() {
        super(HttpStatus.BAD_REQUEST, "Check the submitted fields.");
    }
}
