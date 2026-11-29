package dev.portfolio.tasks;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaskRepository extends JpaRepository<TaskItem, Long> {
    List<TaskItem> findByStatus(TaskStatus status);
}
