package dev.portfolio.tasks.web;

import org.springframework.http.HttpStatus;

/** A failure with a status and a message that is safe to show to the client. */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;

    protected ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
