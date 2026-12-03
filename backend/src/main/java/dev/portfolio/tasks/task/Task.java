package dev.portfolio.tasks.task;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A task on the shared board. The database key stays internal; clients only ever see the random public id,
 * so ids cannot be guessed or counted.
 */
@Entity
@Table(name = "tasks", indexes = {
        @Index(name = "idx_tasks_status", columnList = "status"),
        @Index(name = "idx_tasks_assignee", columnList = "assignee"),
        @Index(name = "idx_tasks_due_date", columnList = "due_date"),
        @Index(name = "idx_tasks_owner", columnList = "owner_id")
})
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long databaseId;

    @Column(name = "public_id", nullable = false, unique = true, updatable = false)
    private UUID publicId = UUID.randomUUID();

    @Column(nullable = false, length = 140)
    private String title;

    @Column(length = 800)
    private String description;

    @Column(nullable = false, length = 100)
    private String assignee;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskStatus status = TaskStatus.TODO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TaskPriority priority = TaskPriority.MEDIUM;

    private LocalDate dueDate;

    /** The account that created the task; null for sample tasks and tasks from before owners existed. */
    @Column(name = "owner_id", updatable = false)
    private UUID ownerId;

    protected Task() {
        // for JPA
    }

    public Task(String title, String description, String assignee, TaskStatus status, TaskPriority priority,
                LocalDate dueDate, UUID ownerId) {
        update(title, description, assignee, status, priority, dueDate);
        this.ownerId = ownerId;
    }

    public void update(String title, String description, String assignee, TaskStatus status, TaskPriority priority, LocalDate dueDate) {
        this.title = title;
        this.description = description;
        this.assignee = assignee;
        this.status = status;
        this.priority = priority;
        this.dueDate = dueDate;
    }

    public void moveTo(TaskStatus status) {
        this.status = status;
    }

    public UUID getPublicId() { return publicId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getAssignee() { return assignee; }
    public TaskStatus getStatus() { return status; }
    public TaskPriority getPriority() { return priority; }
    public LocalDate getDueDate() { return dueDate; }
    public UUID getOwnerId() { return ownerId; }
}
