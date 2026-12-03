package dev.portfolio.tasks.task;

import java.time.LocalDate;
import java.util.List;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Fills an empty board with a few sample tasks so a first-time visitor sees something. */
@Component
class DemoTasks implements ApplicationRunner {

    private final TaskRepository repository;

    DemoTasks(TaskRepository repository) {
        this.repository = repository;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (repository.count() > 0) {
            return;
        }
        LocalDate today = LocalDate.now();
        repository.saveAll(List.of(
                new Task("Review launch plan", "Confirm the release checklist and owners.", "Sample User",
                        TaskStatus.IN_PROGRESS, TaskPriority.HIGH, today.plusDays(2), null),
                new Task("Document API handoff", "Capture the endpoint examples for the team.", "Demo Teammate",
                        TaskStatus.TODO, TaskPriority.MEDIUM, today.plusDays(4), null),
                new Task("Close onboarding checklist", "Archive the completed onboarding steps.", "Sample User",
                        TaskStatus.DONE, TaskPriority.LOW, today.minusDays(1), null)));
    }
}
