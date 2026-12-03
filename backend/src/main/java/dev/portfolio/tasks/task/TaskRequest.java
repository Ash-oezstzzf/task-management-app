package dev.portfolio.tasks.task;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * What a client may send to create or replace a task. Text is cleaned before validation runs, so a title made
 * only of control characters is rejected as blank. Status and priority fall back to the board's defaults.
 */
public record TaskRequest(
        @NotBlank @Size(max = 140) String title,
        @Size(max = 800) String description,
        @NotBlank @Size(max = 100) String assignee,
        TaskStatus status,
        TaskPriority priority,
        LocalDate dueDate) {

    public TaskRequest {
        title = PlainText.clean(title);
        description = PlainText.clean(description);
        assignee = PlainText.clean(assignee);
        status = status == null ? TaskStatus.TODO : status;
        priority = priority == null ? TaskPriority.MEDIUM : priority;
    }
}
