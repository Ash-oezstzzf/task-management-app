package dev.portfolio.tasks.account;

import dev.portfolio.tasks.web.ApiException;
import org.springframework.http.HttpStatus;

public class AccountExistsException extends ApiException {

    public AccountExistsException() {
        super(HttpStatus.CONFLICT, "Account already exists");
    }
}
