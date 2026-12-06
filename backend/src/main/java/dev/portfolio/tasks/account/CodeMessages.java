package dev.portfolio.tasks.account;

import dev.portfolio.tasks.mail.Mailer.Mail;
import java.time.Duration;

/** The two emails the app sends. Plain wording, the code on its own line, nothing to click. */
final class CodeMessages {

    static final String APP = "Taskflow";

    private CodeMessages() {
    }

    static Mail code(String to, CodePurpose purpose, String code, Duration lifetime) {
        long minutes = lifetime.toMinutes();
        return switch (purpose) {
            case VERIFY_EMAIL -> mail(to, "Your " + APP + " sign-up code", code,
                    "Enter this code in " + APP + " to confirm your email address. It works for " + minutes + " minutes.",
                    "If you did not sign up for " + APP + ", ignore this email and no account will be created.");
            case RESET_PASSWORD -> mail(to, "Your " + APP + " password reset code", code,
                    "Enter this code in " + APP + " to choose a new password. It works for " + minutes + " minutes.",
                    "If you did not ask to reset your password, ignore this email. Your password stays the same.");
        };
    }

    private static Mail mail(String to, String subject, String code, String use, String ignore) {
        String text = use + "\n\n    " + code + "\n\n" + ignore + "\n\nNever share this code. " + APP + " will never ask you for it.\n";
        String html = """
                <div style="font-family:system-ui,-apple-system,'Segoe UI',Roboto,Arial,sans-serif;max-width:480px;color:#1d1a22;line-height:1.5">
                  <p>%s</p>
                  <p style="font-size:28px;font-weight:700;letter-spacing:6px;margin:20px 0">%s</p>
                  <p>%s</p>
                  <p style="color:#5b5566;font-size:13px">Never share this code. %s will never ask you for it.</p>
                </div>""".formatted(use, code, ignore, APP);
        return new Mail(to, subject, text, html);
    }
}
