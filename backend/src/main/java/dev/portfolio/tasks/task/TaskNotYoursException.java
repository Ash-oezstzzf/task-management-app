package dev.portfolio.tasks.task;

import dev.portfolio.tasks.web.ApiException;
import org.springframework.http.HttpStatus;

public class TaskNotYoursException extends ApiException {

    public TaskNotYoursException() {
        super(HttpStatus.FORBIDDEN, "Only the person who created this task can change or delete it.");
    }
}
