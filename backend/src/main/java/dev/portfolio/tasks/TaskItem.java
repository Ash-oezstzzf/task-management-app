package dev.portfolio.tasks;

import jakarta.persistence.Entity;
import jakarta.persistence.Column;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonIgnore;

@Entity @Table(name = "tasks", indexes = {@jakarta.persistence.Index(name="idx_tasks_status", columnList="status"), @jakarta.persistence.Index(name="idx_tasks_assignee", columnList="assignee"), @jakarta.persistence.Index(name="idx_tasks_due_date", columnList="due_date")})
public class TaskItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name="id") @JsonIgnore private Long databaseId;
    @Column(name="public_id", nullable=false, unique=true, updatable=false) private UUID publicId=UUID.randomUUID();
    @NotBlank @Size(max = 140) private String title;
    @Size(max = 800) private String description;
    @NotBlank @Size(max = 100) private String assignee;
    @NotNull @Enumerated(EnumType.STRING) private TaskStatus status = TaskStatus.TODO;
    @NotNull @Enumerated(EnumType.STRING) private TaskPriority priority = TaskPriority.MEDIUM;
    private LocalDate dueDate;

    protected TaskItem() { }
    @jakarta.persistence.PrePersist @jakarta.persistence.PreUpdate
    private void sanitize() { title=clean(title); description=clean(description); assignee=clean(assignee); }
    private String clean(String value) { return value == null ? null : value.strip().replaceAll("[\\p{Cntrl}&&[^\\t]]", ""); }
    public UUID getId() { return publicId; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getAssignee() { return assignee; }
    public void setAssignee(String assignee) { this.assignee = assignee; }
    public TaskStatus getStatus() { return status; }
    public void setStatus(TaskStatus status) { this.status = status; }
    public TaskPriority getPriority() { return priority; }
    public void setPriority(TaskPriority priority) { this.priority = priority; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
}
