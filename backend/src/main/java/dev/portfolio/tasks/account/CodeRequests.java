package dev.portfolio.tasks.account;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Request bodies for the email-code endpoints. */
public final class CodeRequests {

    private CodeRequests() {
    }

    /** Ask for a code: a new sign-up code, or a password reset code. */
    public record SendCode(@NotBlank @Email @Size(max = 254) String email) {
    }

    public record VerifyEmail(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Pattern(regexp = "[0-9]{6}") String code) {
    }

    public record ResetPassword(
            @NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Pattern(regexp = "[0-9]{6}") String code,
            @NotBlank @Size(min = 12, max = 72) String password) {

        @Override
        public String toString() {
            return "ResetPassword[email=" + email + ", code=***, password=***]";
        }
    }

    /** Sign-up worked, but the account waits for the emailed code before anyone can sign in. */
    public record PendingVerification(String email, boolean verificationRequired) {

        static PendingVerification of(String email) {
            return new PendingVerification(email, true);
        }
    }
}
