package dev.portfolio.tasks;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Taskflow API. Packages by feature: {@code task} (the board), {@code account} (sign-up, sign-in, tokens,
 * admin), {@code security} (HTTP security, JWT, rate limits) and {@code web} (errors, logging, SPA routes).
 */
@SpringBootApplication
public class TaskApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(TaskApiApplication.class, args);
    }
}
