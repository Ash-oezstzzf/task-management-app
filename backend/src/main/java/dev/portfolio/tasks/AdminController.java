package dev.portfolio.tasks;
import java.time.Instant;import java.util.*;import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/admin") public class AdminController{private final AppUserRepository users;public AdminController(AppUserRepository users){this.users=users;}@GetMapping("/accounts") public List<AccountSummary> accounts(){return users.findAll().stream().map(u->new AccountSummary(u.getId(),u.getEmail(),u.getRole(),u.getCreatedAt())).toList();}public record AccountSummary(UUID id,String email,AppRole role,Instant createdAt){}}
