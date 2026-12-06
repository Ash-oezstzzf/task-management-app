package dev.portfolio.tasks.mail;

/** Sends one plain email. Which implementation runs is decided in {@link MailConfig}. */
public interface Mailer {

    /** False when no mail provider is configured: sign-up then skips email codes, as before they existed. */
    boolean enabled();

    void send(Mail mail);

    /** One message to one recipient, with a plain-text and an HTML body. */
    record Mail(String to, String subject, String text, String html) {

        @Override
        public String toString() {
            // Bodies carry one-time codes, so they stay out of logs and exception messages.
            return "Mail[subject=" + subject + "]";
        }
    }

    /** No provider configured. */
    Mailer OFF = new Mailer() {
        @Override
        public boolean enabled() {
            return false;
        }

        @Override
        public void send(Mail mail) {
            throw new IllegalStateException("No mail provider is configured");
        }
    };
}
