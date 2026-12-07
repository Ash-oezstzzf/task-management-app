package dev.portfolio.tasks.account;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);

    List<AppUser> findByEmailEndingWithAndCreatedAtBefore(String suffix, Instant cutoff);

    List<AppUser> findByEmailVerifiedFalseAndCreatedAtBefore(Instant cutoff);

    /** Checked on every request (see SessionCheck), so it reads one column rather than the whole account. */
    @Query("select u.sessionVersion from AppUser u where u.id = :id")
    Optional<Integer> findSessionVersion(UUID id);
}
