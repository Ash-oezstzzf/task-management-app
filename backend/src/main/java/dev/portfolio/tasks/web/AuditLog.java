package dev.portfolio.tasks.web;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;

/**
 * Security-relevant events (sign-ins, lockouts, denied access, changes) on a dedicated "audit" logger, so they
 * can be routed and kept separately from ordinary logs. Users appear by id; an email typed at sign-in appears
 * only as a short one-way hash, enough to correlate attempts without storing the address (data minimisation).
 */
@Component
public class AuditLog {

    private static final Logger log = LoggerFactory.getLogger("audit");

    public void event(String type, UUID actor) {
        log.info("audit event={} actor={} ip={} requestId={}", type, actor, MDC.get(RequestLogFilter.CLIENT_IP),
                MDC.get(RequestLogFilter.REQUEST_ID));
    }

    public void event(String type, UUID actor, String targetType, Object target) {
        log.info("audit event={} actor={} target={}:{} ip={} requestId={}", type, actor, targetType, target,
                MDC.get(RequestLogFilter.CLIENT_IP), MDC.get(RequestLogFilter.REQUEST_ID));
    }

    public void anonymous(String type, String email) {
        log.info("audit event={} actor=anonymous emailRef={} ip={} requestId={}", type, emailRef(email),
                MDC.get(RequestLogFilter.CLIENT_IP), MDC.get(RequestLogFilter.REQUEST_ID));
    }

    static String emailRef(String email) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(email.strip().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash, 0, 6);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
