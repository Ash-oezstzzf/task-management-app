package dev.portfolio.tasks.web;

import org.springframework.http.HttpStatus;

/** A failure with a status and a message that is safe to show to the client. */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String reason;

    protected ApiException(HttpStatus status, String message) {
        this(status, message, null);
    }

    /** reason: a stable code the browser app can tell apart (the message is English and may change). */
    protected ApiException(HttpStatus status, String message, String reason) {
        super(message);
        this.status = status;
        this.reason = reason;
    }

    public HttpStatus status() {
        return status;
    }

    public String reason() {
        return reason;
    }
}
