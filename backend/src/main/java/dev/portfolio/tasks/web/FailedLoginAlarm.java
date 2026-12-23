package dev.portfolio.tasks.web;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Raises one alert line when failed sign-ins across all accounts pass a threshold within a five-minute window,
 * the usual sign of credential stuffing that per-IP limits alone can miss (many IPs, many accounts). The line
 * goes to a dedicated "alert" logger at WARN so a log search or a log-based alert can pick it up; it carries
 * only counts, no emails or IPs. Per-account lockout and per-IP rate limits still do the blocking.
 */
@Component
public class FailedLoginAlarm {

    static final Duration WINDOW = Duration.ofMinutes(5);
    private static final Logger log = LoggerFactory.getLogger("alert");

    private final int threshold;
    private final Clock clock;
    private Instant windowStart = Instant.EPOCH;
    private int count;
    private boolean raised;

    @Autowired
    public FailedLoginAlarm(@Value("${LOGIN_FAILURE_ALERT_THRESHOLD:50}") int threshold) {
        this(threshold, Clock.systemUTC());
    }

    FailedLoginAlarm(int threshold, Clock clock) {
        this.threshold = threshold;
        this.clock = clock;
    }

    /** Counts one failed sign-in; returns true when this one raised the alert for the current window. */
    public synchronized boolean record() {
        Instant now = clock.instant();
        if (!now.isBefore(windowStart.plus(WINDOW))) {
            windowStart = now;
            count = 0;
            raised = false;
        }
        count++;
        if (raised || count < threshold) return false;
        raised = true;
        log.warn("alert event=LOGIN_FAILURE_SPIKE count={} windowMinutes={} since={}", count, WINDOW.toMinutes(), windowStart);
        return true;
    }
}
