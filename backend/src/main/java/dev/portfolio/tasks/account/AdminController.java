package dev.portfolio.tasks.account;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin-only views. Access is restricted to ROLE_ADMIN in the security configuration. */
@RestController
@RequestMapping("/api/admin")
@SecurityRequirement(name = "session")
public class AdminController {

    private final AppUserRepository users;

    public AdminController(AppUserRepository users) {
        this.users = users;
    }

    @GetMapping("/accounts")
    @Transactional(readOnly = true)
    public List<AccountSummary> accounts() {
        return users.findAll().stream().map(AccountSummary::from).toList();
    }
}
