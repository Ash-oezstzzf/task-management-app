package dev.portfolio.tasks.task;

import dev.portfolio.tasks.security.CurrentUser;
import dev.portfolio.tasks.web.AuditLog;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of the task board. Everyone signed in sees the whole board and may move tasks between columns;
 * only a task's creator (or an admin) may edit or delete it. Entities never leave this layer.
 */
@Service
@Transactional
public class TaskService {

    private final TaskRepository repository;
    private final MeterRegistry metrics;
    private final AuditLog audit;

    public TaskService(TaskRepository repository, MeterRegistry metrics, AuditLog audit) {
        this.repository = repository;
        this.metrics = metrics;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> list(TaskStatus status, CurrentUser user) {
        List<Task> tasks = status == null
                ? repository.findAllByOrderByDatabaseIdAsc()
                : repository.findByStatusOrderByDatabaseIdAsc(status);
        return tasks.stream().map(task -> TaskResponse.from(task, user)).toList();
    }

    @Transactional(readOnly = true)
    public TaskResponse get(UUID id, CurrentUser user) {
        return TaskResponse.from(find(id), user);
    }

    public TaskResponse create(TaskRequest request, CurrentUser user) {
        Task task = repository.save(new Task(request.title(), request.description(), request.assignee(),
                request.status(), request.priority(), request.dueDate(), user.id()));
        metrics.counter("taskflow.tasks.created").increment();
        audit.event("TASK_CREATED", user.id(), "task", task.getPublicId());
        return TaskResponse.from(task, user);
    }

    public TaskResponse replace(UUID id, TaskRequest request, CurrentUser user) {
        Task task = findChangeable(id, user);
        task.update(request.title(), request.description(), request.assignee(),
                request.status(), request.priority(), request.dueDate());
        audit.event("TASK_UPDATED", user.id(), "task", id);
        return TaskResponse.from(task, user);
    }

    public TaskResponse changeStatus(UUID id, TaskStatus status, CurrentUser user) {
        Task task = find(id);
        task.moveTo(status);
        metrics.counter("taskflow.tasks.moved", "status", status.name()).increment();
        return TaskResponse.from(task, user);
    }

    public void delete(UUID id, CurrentUser user) {
        repository.delete(findChangeable(id, user));
        metrics.counter("taskflow.tasks.deleted").increment();
        audit.event("TASK_DELETED", user.id(), "task", id);
    }

    private Task find(UUID id) {
        return repository.findByPublicId(id).orElseThrow(TaskNotFoundException::new);
    }

    private Task findChangeable(UUID id, CurrentUser user) {
        Task task = find(id);
        if (!user.mayChange(task.getOwnerId())) {
            audit.event("ACCESS_DENIED", user.id(), "task", id);
            throw new TaskNotYoursException();
        }
        return task;
    }
}
