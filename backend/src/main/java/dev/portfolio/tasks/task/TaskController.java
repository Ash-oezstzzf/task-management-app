package dev.portfolio.tasks.task;

import dev.portfolio.tasks.security.CurrentUser;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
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

@RestController
@RequestMapping("/api/tasks")
@SecurityRequirement(name = "session")
public class TaskController {

    private final TaskService tasks;

    public TaskController(TaskService tasks) {
        this.tasks = tasks;
    }

    @GetMapping
    public List<TaskResponse> list(@RequestParam(required = false) TaskStatus status, CurrentUser user) {
        return tasks.list(status, user);
    }

    @GetMapping("/{id}")
    public TaskResponse get(@PathVariable UUID id, CurrentUser user) {
        return tasks.get(id, user);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse create(@Valid @RequestBody TaskRequest request, CurrentUser user) {
        return tasks.create(request, user);
    }

    @PutMapping("/{id}")
    public TaskResponse replace(@PathVariable UUID id, @Valid @RequestBody TaskRequest request, CurrentUser user) {
        return tasks.replace(id, request, user);
    }

    @PatchMapping("/{id}/status")
    public TaskResponse changeStatus(@PathVariable UUID id, @Valid @RequestBody StatusUpdate update, CurrentUser user) {
        return tasks.changeStatus(id, update.status(), user);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, CurrentUser user) {
        tasks.delete(id, user);
    }
}
