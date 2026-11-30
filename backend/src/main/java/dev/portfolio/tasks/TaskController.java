package dev.portfolio.tasks;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/tasks")
public class TaskController {
    private final TaskRepository repository;
    public TaskController(TaskRepository repository) { this.repository = repository; }
    @GetMapping public List<TaskItem> list(@RequestParam(required = false) TaskStatus status) {
        return status == null ? repository.findAll() : repository.findByStatus(status);
    }
    @GetMapping("/{id}") public TaskItem get(@PathVariable UUID id) { return find(id); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public TaskItem create(@Valid @RequestBody TaskItem task) {
        return repository.save(task);
    }
    @PutMapping("/{id}") public TaskItem replace(@PathVariable UUID id, @Valid @RequestBody TaskItem input) {
        TaskItem current = find(id);
        current.setTitle(input.getTitle()); current.setDescription(input.getDescription());
        current.setAssignee(input.getAssignee()); current.setPriority(input.getPriority());
        current.setDueDate(input.getDueDate()); current.setStatus(input.getStatus());
        return repository.save(current);
    }
    @PatchMapping("/{id}/status") public TaskItem changeStatus(@PathVariable UUID id, @Valid @RequestBody StatusUpdate update) {
        TaskItem task = find(id); task.setStatus(update.status()); return repository.save(task);
    }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable UUID id) {
        repository.delete(find(id));
    }
    private TaskItem find(UUID id) {
        return repository.findByPublicId(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Task not found"));
    }
    public record StatusUpdate(@jakarta.validation.constraints.NotNull TaskStatus status) { }
}
