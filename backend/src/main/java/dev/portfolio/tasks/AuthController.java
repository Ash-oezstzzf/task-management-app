package dev.portfolio.tasks;
import jakarta.validation.Valid; import jakarta.validation.constraints.*; import org.springframework.http.HttpStatus; import org.springframework.security.crypto.password.PasswordEncoder; import org.springframework.web.bind.annotation.*; import org.springframework.web.server.ResponseStatusException; import java.util.Map;
@RestController @RequestMapping("/api/auth") public class AuthController {
 private final AppUserRepository users;private final PasswordEncoder passwords;private final TokenService tokens;
 public AuthController(AppUserRepository u,PasswordEncoder p,TokenService t){users=u;passwords=p;tokens=t;}
 @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED) public Map<String,String> register(@Valid @RequestBody Credentials c){String e=c.email().strip().toLowerCase(java.util.Locale.ROOT);if(users.findByEmail(e).isPresent())throw new ResponseStatusException(HttpStatus.CONFLICT,"Account already exists");AppUser u=users.save(new AppUser(e,passwords.encode(c.password())));return Map.of("token",tokens.issue(e,u.getRole()));}
 @PostMapping("/login") public Map<String,String> login(@Valid @RequestBody Credentials c){String e=c.email().strip().toLowerCase(java.util.Locale.ROOT);AppUser u=users.findByEmail(e).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Email or password is incorrect"));if(!passwords.matches(c.password(),u.getPasswordHash()))throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Email or password is incorrect");return Map.of("token",tokens.issue(e,u.getRole()));}
 public record Credentials(@NotBlank @Email @Size(max=254) String email,@NotBlank @Size(min=12,max=72) String password){}
}
