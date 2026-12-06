package dev.portfolio.tasks.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Local development only (MAIL_LOG_ONLY=true): writes each email to the log instead of sending it. */
class LogMailer implements Mailer {

    private static final Logger log = LoggerFactory.getLogger(LogMailer.class);

    LogMailer() {
        log.warn("MAIL_LOG_ONLY is on: emails, including one-time codes, are written to the log. Never use this in production.");
    }

    @Override
    public boolean enabled() {
        return true;
    }

    @Override
    public void send(Mail mail) {
        log.info("Email to {}\nSubject: {}\n\n{}", mail.to(), mail.subject(), mail.text());
    }
}
