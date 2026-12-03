package dev.portfolio.tasks.task;

import dev.portfolio.tasks.web.ApiException;
import org.springframework.http.HttpStatus;

public class TaskNotFoundException extends ApiException {

    public TaskNotFoundException() {
        super(HttpStatus.NOT_FOUND, "Task not found");
    }
}
