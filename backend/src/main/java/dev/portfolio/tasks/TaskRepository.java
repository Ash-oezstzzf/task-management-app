package dev.portfolio.tasks;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<TaskItem, Long> {
    java.util.Optional<TaskItem> findByPublicId(UUID id);
    List<TaskItem> findByStatus(TaskStatus status);
}
