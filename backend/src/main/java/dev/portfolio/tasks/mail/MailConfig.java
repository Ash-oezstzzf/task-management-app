package dev.portfolio.tasks.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Brevo when BREVO_API_KEY and MAIL_FROM (a sender address verified in Brevo) are set; the log for local
 * development with MAIL_LOG_ONLY=true; otherwise no email, and email codes stay switched off.
 */
@Configuration
class MailConfig {

    @Bean
    Mailer mailer(@Value("${BREVO_API_KEY:}") String apiKey,
                  @Value("${MAIL_FROM:}") String from,
                  @Value("${MAIL_FROM_NAME:Taskflow}") String fromName,
                  @Value("${MAIL_LOG_ONLY:false}") boolean logOnly) {
        if (!apiKey.isBlank() && !from.isBlank()) {
            return new BrevoMailer(apiKey, from, fromName);
        }
        return logOnly ? new LogMailer() : Mailer.OFF;
    }
}
