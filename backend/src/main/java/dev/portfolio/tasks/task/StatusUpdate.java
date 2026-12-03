package dev.portfolio.tasks.task;

import jakarta.validation.constraints.NotNull;

public record StatusUpdate(@NotNull TaskStatus status) {
}
