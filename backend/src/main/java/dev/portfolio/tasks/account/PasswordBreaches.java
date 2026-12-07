package dev.portfolio.tasks.account;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Refuses passwords that appear in known data breaches, using the free Pwned Passwords range API
 * (haveibeenpwned.com) with k-anonymity: only the first 5 of the 40 hex characters of the password's SHA-1 leave
 * the server, and the answer lists every breached hash that starts with them. "Add-Padding" hides how many there
 * really are. If the service cannot be reached the password is let through (the length rule still applies), so
 * an outage elsewhere never blocks sign-ups. BREACHED_PASSWORD_CHECK=false switches the check off.
 */
@Component
public class PasswordBreaches {

    /** Fetches the range answer for a 5-character SHA-1 prefix: lines of "SUFFIX:COUNT". */
    @FunctionalInterface
    public interface RangeLookup {
        String suffixes(String prefix) throws IOException, InterruptedException;
    }

    private static final Logger log = LoggerFactory.getLogger(PasswordBreaches.class);
    private static final URI API = URI.create("https://api.pwnedpasswords.com/range/");
    private static final Duration TIMEOUT = Duration.ofSeconds(3);

    private final boolean enabled;
    private final RangeLookup lookup;

    @Autowired
    public PasswordBreaches(@Value("${BREACHED_PASSWORD_CHECK:true}") boolean enabled) {
        this(enabled, pwnedPasswords());
    }

    public PasswordBreaches(boolean enabled, RangeLookup lookup) {
        this.enabled = enabled;
        this.lookup = lookup;
    }

    /** Throws when the password is known from a breach. */
    public void requireUnbreached(String password) {
        if (breached(password)) {
            throw PasswordException.breached();
        }
    }

    boolean breached(String password) {
        if (!enabled) {
            return false;
        }
        String hash = sha1(password);
        String prefix = hash.substring(0, 5);
        String suffix = hash.substring(5);
        String answer;
        try {
            answer = lookup.suffixes(prefix);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        } catch (IOException | RuntimeException e) {
            log.warn("breached-password check unavailable, password allowed: {}", e.toString());
            return false;
        }
        if (answer == null) {
            return false;
        }
        for (String line : answer.split("\\R")) {
            int colon = line.indexOf(':');
            if (colon == 40 - 5 && line.regionMatches(true, 0, suffix, 0, suffix.length())) {
                // Padding entries carry a count of 0 and are not real breaches.
                return !line.substring(colon + 1).strip().equals("0");
            }
        }
        return false;
    }

    static String sha1(String password) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1").digest(password.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).toUpperCase(Locale.ROOT);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-1 is always available", e);
        }
    }

    private static RangeLookup pwnedPasswords() {
        HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
        return prefix -> {
            HttpRequest request = HttpRequest.newBuilder(API.resolve(prefix))
                    .timeout(TIMEOUT)
                    .header("Add-Padding", "true")
                    .header("User-Agent", "taskflow-api")
                    .GET().build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IOException("status " + response.statusCode());
            }
            return response.body();
        };
    }
}
