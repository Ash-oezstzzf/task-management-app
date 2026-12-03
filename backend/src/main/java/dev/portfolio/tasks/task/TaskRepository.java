package dev.portfolio.tasks.task;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<Task, Long> {

    Optional<Task> findByPublicId(UUID publicId);

    List<Task> findAllByOrderByDatabaseIdAsc();

    List<Task> findByStatusOrderByDatabaseIdAsc(TaskStatus status);
}
