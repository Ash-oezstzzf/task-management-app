package dev.portfolio.tasks.task;

import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use cases of the task board. Controllers stay thin; entities never leave this layer. */
@Service
@Transactional
public class TaskService {

    private final TaskRepository repository;
    private final MeterRegistry metrics;

    public TaskService(TaskRepository repository, MeterRegistry metrics) {
        this.repository = repository;
        this.metrics = metrics;
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> list(TaskStatus status) {
        List<Task> tasks = status == null
                ? repository.findAllByOrderByDatabaseIdAsc()
                : repository.findByStatusOrderByDatabaseIdAsc(status);
        return tasks.stream().map(TaskResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public TaskResponse get(UUID id) {
        return TaskResponse.from(find(id));
    }

    public TaskResponse create(TaskRequest request) {
        Task task = repository.save(new Task(request.title(), request.description(), request.assignee(),
                request.status(), request.priority(), request.dueDate()));
        metrics.counter("taskflow.tasks.created").increment();
        return TaskResponse.from(task);
    }

    public TaskResponse replace(UUID id, TaskRequest request) {
        Task task = find(id);
        task.update(request.title(), request.description(), request.assignee(),
                request.status(), request.priority(), request.dueDate());
        return TaskResponse.from(task);
    }

    public TaskResponse changeStatus(UUID id, TaskStatus status) {
        Task task = find(id);
        task.moveTo(status);
        metrics.counter("taskflow.tasks.moved", "status", status.name()).increment();
        return TaskResponse.from(task);
    }

    public void delete(UUID id) {
        repository.delete(find(id));
        metrics.counter("taskflow.tasks.deleted").increment();
    }

    private Task find(UUID id) {
        return repository.findByPublicId(id).orElseThrow(TaskNotFoundException::new);
    }
}
