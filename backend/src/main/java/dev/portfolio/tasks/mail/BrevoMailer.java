package dev.portfolio.tasks.mail;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Sends through Brevo's HTTP API (free plan: 300 emails a day). HTTP rather than SMTP because Render's free
 * plan blocks outgoing SMTP ports. Messages go out on a background thread, so a request never waits for Brevo
 * and its timing does not reveal whether an email was sent (for example, whether an account exists).
 */
class BrevoMailer implements Mailer, DisposableBean {

    static final String URL = "https://api.brevo.com/v3/smtp/email";

    private static final Logger log = LoggerFactory.getLogger(BrevoMailer.class);

    private final RestClient http;
    private final Sender sender;
    private final ExecutorService outbox = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "mail-outbox");
        thread.setDaemon(true);
        return thread;
    });

    BrevoMailer(String apiKey, String fromEmail, String fromName) {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.http = RestClient.builder().requestFactory(factory)
                .defaultHeader("api-key", apiKey.strip())
                .build();
        this.sender = new Sender(fromName, fromEmail.strip());
    }

    @Override
    public boolean enabled() {
        return true;
    }

    @Override
    public void send(Mail mail) {
        outbox.execute(() -> deliver(mail));
    }

    private void deliver(Mail mail) {
        try {
            http.post().uri(URL)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(new Message(sender, List.of(new Recipient(mail.to())), mail.subject(), mail.text(), mail.html()))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            // The person can ask for a new code; the address itself is not logged.
            log.warn("Brevo did not accept an email ({}): {}", mail, e.getMessage());
        }
    }

    @Override
    public void destroy() {
        outbox.shutdown();
    }

    record Sender(String name, String email) {
    }

    record Recipient(String email) {
    }

    record Message(Sender sender, List<Recipient> to, String subject, String textContent, String htmlContent) {
    }
}
