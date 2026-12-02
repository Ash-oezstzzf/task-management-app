package dev.portfolio.tasks;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiErrorHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiErrorHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<?> invalid(MethodArgumentNotValidException e, HttpServletRequest q) {
        return clientError(HttpStatus.BAD_REQUEST, "Check the submitted fields.", q);
    }

    /** Malformed IDs (e.g. a non-UUID path segment) and unreadable JSON are client errors, not server failures. */
    @ExceptionHandler({MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class})
    ResponseEntity<?> malformed(Exception e, HttpServletRequest q) {
        return clientError(HttpStatus.BAD_REQUEST, "The request is malformed.", q);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<?> failed(Exception e, HttpServletRequest q) {
        if (e instanceof ResponseStatusException s) {
            return ResponseEntity.status(s.getStatusCode())
                    .body(Map.of("error", s.getReason() == null ? "Request failed." : s.getReason(), "path", q.getRequestURI()));
        }
        // Spring's own web exceptions (404 no route, 405 wrong method, 415 media type, ...) carry their status.
        if (e instanceof ErrorResponse r && r.getStatusCode().is4xxClientError()) {
            return ResponseEntity.status(r.getStatusCode()).body(Map.of("error", "Request failed.", "path", q.getRequestURI()));
        }
        String id = UUID.randomUUID().toString();
        log.error("requestId={} path={} internal request failure", id, q.getRequestURI(), e);
        return ResponseEntity.status(500).body(Map.of("error", "Something went wrong. Please try again.", "requestId", id));
    }

    private static ResponseEntity<?> clientError(HttpStatus status, String message, HttpServletRequest q) {
        return ResponseEntity.status(status).body(Map.of("error", message, "path", q.getRequestURI()));
    }
}
