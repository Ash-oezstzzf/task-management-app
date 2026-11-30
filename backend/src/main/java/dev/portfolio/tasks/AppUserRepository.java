package dev.portfolio.tasks;
import java.util.*; import org.springframework.data.jpa.repository.JpaRepository;
public interface AppUserRepository extends JpaRepository<AppUser,UUID>{Optional<AppUser> findByEmail(String email);}
