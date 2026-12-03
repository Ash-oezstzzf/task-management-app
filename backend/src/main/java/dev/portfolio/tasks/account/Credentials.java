package dev.portfolio.tasks.account;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Sign-up and sign-in body. 72 characters is BCrypt's input limit. "website" is a honeypot: the sign-up form
 * hides it from people, so only bots fill it in. "captchaToken" is the Cloudflare Turnstile token (sign-up only,
 * see {@link HumanCheck}).
 */
public record Credentials(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 12, max = 72) String password,
        @Size(max = 200) String website,
        @Size(max = HumanCheck.MAX_TOKEN_LENGTH) String captchaToken) {

    boolean looksAutomated() {
        return website != null && !website.isBlank();
    }

    @Override
    public String toString() {
        return "Credentials[email=" + email + ", password=***]";
    }
}
