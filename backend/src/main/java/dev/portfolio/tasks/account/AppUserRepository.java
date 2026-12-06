package dev.portfolio.tasks.account;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);

    List<AppUser> findByEmailEndingWithAndCreatedAtBefore(String suffix, Instant cutoff);

    List<AppUser> findByEmailVerifiedFalseAndCreatedAtBefore(Instant cutoff);
}
