package dev.portfolio.tasks.task;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import dev.portfolio.tasks.security.CurrentUser;
import java.time.LocalDate;
import java.util.UUID;

/** The task as clients see it: the public id (never the database key), and whether the caller may change it. */
@JsonPropertyOrder({"id", "title", "description", "assignee", "status", "priority", "dueDate", "canEdit"})
public record TaskResponse(
        UUID id,
        String title,
        String description,
        String assignee,
        TaskStatus status,
        TaskPriority priority,
        LocalDate dueDate,
        boolean canEdit) {

    static TaskResponse from(Task task, CurrentUser user) {
        return new TaskResponse(task.getPublicId(), task.getTitle(), task.getDescription(), task.getAssignee(),
                task.getStatus(), task.getPriority(), task.getDueDate(), user.mayChange(task.getOwnerId()));
    }
}
