package dev.portfolio.tasks.account;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Cloudflare Turnstile check on sign-up: the browser solves a (usually invisible) challenge and sends the
 * resulting token, which is verified here with Cloudflare before an account is created.
 * <p>
 * Off unless {@code TURNSTILE_SECRET_KEY} and {@code TURNSTILE_SITE_KEY} are set, so tests and local runs need
 * no Cloudflare account. When on, it fails closed: if Cloudflare cannot be reached, sign-up waits until it can.
 */
@Component
public class HumanCheck {

    static final String VERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";
    /** Turnstile tokens are at most 2048 characters. */
    static final int MAX_TOKEN_LENGTH = 2048;

    private static final Logger log = LoggerFactory.getLogger(HumanCheck.class);

    private final String siteKey;
    private final String secretKey;
    private final RestClient http;

    @Autowired
    public HumanCheck(@Value("${TURNSTILE_SITE_KEY:}") String siteKey,
                      @Value("${TURNSTILE_SECRET_KEY:}") String secretKey) {
        this(siteKey, secretKey, RestClient.builder().requestFactory(timeouts()));
    }

    HumanCheck(String siteKey, String secretKey, RestClient.Builder http) {
        this.siteKey = siteKey.strip();
        this.secretKey = secretKey.strip();
        this.http = http.build();
    }

    public boolean enabled() {
        return !siteKey.isEmpty() && !secretKey.isEmpty();
    }

    /** The public key the browser needs to show the widget; null when the check is off. */
    public String siteKey() {
        return enabled() ? siteKey : null;
    }

    public boolean passes(String token, String clientIp) {
        if (!enabled()) {
            return true;
        }
        if (token == null || token.isBlank() || token.length() > MAX_TOKEN_LENGTH) {
            return false;
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("secret", secretKey);
        form.add("response", token);
        if (clientIp != null) {
            form.add("remoteip", clientIp);
        }
        try {
            Verdict verdict = http.post().uri(VERIFY_URL)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(Verdict.class);
            if (verdict == null || !verdict.success()) {
                log.info("Turnstile rejected a sign-up token: {}", verdict == null ? "empty answer" : verdict.errorCodes());
                return false;
            }
            return true;
        } catch (RestClientException e) {
            log.warn("Turnstile verification failed: {}", e.getMessage());
            return false;
        }
    }

    private static JdkClientHttpRequestFactory timeouts() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        return factory;
    }

    record Verdict(boolean success, @JsonProperty("error-codes") List<String> errorCodes) {
    }
}
