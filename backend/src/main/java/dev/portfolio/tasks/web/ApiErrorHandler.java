package dev.portfolio.tasks.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Turns exceptions into short {"error": ...} bodies. Client errors explain what to fix; server errors only
 * return the request id, and the details go to the log under that id.
 */
@RestControllerAdvice
public class ApiErrorHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiErrorHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Map<String, String>> apiError(ApiException e, HttpServletRequest request) {
        if (e.reason() != null) {
            return ResponseEntity.status(e.status())
                    .body(Map.of("error", e.getMessage(), "reason", e.reason(), "path", request.getRequestURI()));
        }
        return error(e.status(), e.getMessage(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, String>> invalid(MethodArgumentNotValidException e, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "Check the submitted fields.", request);
    }

    /** Malformed ids (e.g. a non-UUID path segment) and unreadable JSON are client errors, not server failures. */
    @ExceptionHandler({MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class})
    ResponseEntity<Map<String, String>> malformed(Exception e, HttpServletRequest request) {
        return error(HttpStatus.BAD_REQUEST, "The request is malformed.", request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String, String>> failed(Exception e, HttpServletRequest request) {
        // Spring's own web exceptions (404 no route, 405 wrong method, 415 media type, ...) carry their status.
        if (e instanceof ErrorResponse response && response.getStatusCode().is4xxClientError()) {
            return error(response.getStatusCode(), "Request failed.", request);
        }
        String requestId = MDC.get(RequestLogFilter.REQUEST_ID);
        log.error("internal request failure path={}", request.getRequestURI(), e);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", "Something went wrong. Please try again.",
                        "requestId", requestId == null ? "unknown" : requestId));
    }

    private static ResponseEntity<Map<String, String>> error(HttpStatusCode status, String message, HttpServletRequest request) {
        return ResponseEntity.status(status).body(Map.of("error", message, "path", request.getRequestURI()));
    }
}
