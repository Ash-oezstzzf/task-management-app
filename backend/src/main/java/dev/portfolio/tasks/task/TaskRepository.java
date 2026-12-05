package dev.portfolio.tasks.task;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<Task, Long> {

    Optional<Task> findByPublicId(UUID publicId);

    List<Task> findAllByOrderByDatabaseIdAsc();

    long deleteByOwnerIdIn(Collection<UUID> ownerIds);

    List<Task> findByStatusOrderByDatabaseIdAsc(TaskStatus status);
}
