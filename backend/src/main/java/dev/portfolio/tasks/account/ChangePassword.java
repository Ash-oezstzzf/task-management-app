package dev.portfolio.tasks.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Changing the password while signed in: the current one proves it is really the owner at the keyboard. */
public record ChangePassword(
        @NotBlank @Size(max = 72) String currentPassword,
        @NotBlank @Size(min = 12, max = 72) String newPassword) {

    @Override
    public String toString() {
        return "ChangePassword[currentPassword=***, newPassword=***]";
    }
}
