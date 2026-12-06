package dev.portfolio.tasks.support;

import dev.portfolio.tasks.account.EmailDomains;
import dev.portfolio.tasks.mail.Mailer;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Switches email codes on for a test: a mailer that keeps what it "sends", and DNS answers without a network
 * (every domain takes mail except nomail.test).
 */
@TestConfiguration
public class MailTestConfig {

    public static final String NO_MAIL_DOMAIN = "nomail.test";

    @Bean
    @Primary
    RecordingMailer recordingMailer() {
        return new RecordingMailer();
    }

    @Bean
    @Primary
    EmailDomains offlineEmailDomains() {
        return new EmailDomains(domain -> domain.equals(NO_MAIL_DOMAIN) ? EmailDomains.Mail.NONE : EmailDomains.Mail.ACCEPTED);
    }

    public static class RecordingMailer implements Mailer {

        private static final Pattern CODE = Pattern.compile("\\b(\\d{6})\\b");

        private final List<Mail> sent = new CopyOnWriteArrayList<>();

        @Override
        public boolean enabled() {
            return true;
        }

        @Override
        public void send(Mail mail) {
            sent.add(mail);
        }

        public List<Mail> to(String email) {
            return sent.stream().filter(mail -> mail.to().equalsIgnoreCase(email)).toList();
        }

        /** The code in the newest email to this address. */
        public String lastCode(String email) {
            List<Mail> mails = to(email);
            if (mails.isEmpty()) {
                throw new AssertionError("No email was sent to " + email);
            }
            Matcher matcher = CODE.matcher(mails.get(mails.size() - 1).text());
            if (!matcher.find()) {
                throw new AssertionError("The email has no code");
            }
            return matcher.group(1);
        }
    }
}
