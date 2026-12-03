package dev.portfolio.tasks.account;

import dev.portfolio.tasks.web.ApiException;
import org.springframework.http.HttpStatus;

/** The Turnstile token was missing, expired or rejected by Cloudflare. */
public class HumanCheckFailedException extends ApiException {

    public HumanCheckFailedException() {
        super(HttpStatus.UNPROCESSABLE_CONTENT, "Please complete the human check and try again.");
    }
}
