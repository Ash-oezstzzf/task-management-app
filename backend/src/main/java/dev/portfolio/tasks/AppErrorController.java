package dev.portfolio.tasks;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Replaces Spring Boot's default error page. Errors forwarded by the container keep their status
 * with a short, generic message (no exception details); a direct visit to /error is a plain 404.
 */
@RestController
public class AppErrorController implements ErrorController {

    @RequestMapping("/error")
    public ResponseEntity<Map<String, String>> error(HttpServletRequest request) {
        Object code = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        HttpStatus status = code instanceof Integer value && HttpStatus.resolve(value) != null ? HttpStatus.valueOf(value) : HttpStatus.NOT_FOUND;
        String message = status == HttpStatus.NOT_FOUND ? "Not found."
                : status.is5xxServerError() ? "Something went wrong. Please try again." : "Request failed.";
        return ResponseEntity.status(status).body(Map.of("error", message));
    }
}