package dev.portfolio.tasks.account;

import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

interface EmailCodeRepository extends JpaRepository<EmailCode, UUID> {

    /** Locked, so two guesses sent at the same moment cannot both slip under the attempt limit. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<EmailCode> findByUserIdAndPurpose(UUID userId, CodePurpose purpose);

    void deleteByUserIdIn(Collection<UUID> userIds);
}
