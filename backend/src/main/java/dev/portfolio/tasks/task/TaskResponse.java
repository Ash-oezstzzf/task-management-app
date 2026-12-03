package dev.portfolio.tasks.task;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.time.LocalDate;
import java.util.UUID;

/** The task as clients see it: the public id, never the internal database key. */
@JsonPropertyOrder({"id", "title", "description", "assignee", "status", "priority", "dueDate"})
public record TaskResponse(
        UUID id,
        String title,
        String description,
        String assignee,
        TaskStatus status,
        TaskPriority priority,
        LocalDate dueDate) {

    static TaskResponse from(Task task) {
        return new TaskResponse(task.getPublicId(), task.getTitle(), task.getDescription(), task.getAssignee(),
                task.getStatus(), task.getPriority(), task.getDueDate());
    }
}
