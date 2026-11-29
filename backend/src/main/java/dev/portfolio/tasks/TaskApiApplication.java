package dev.portfolio.tasks;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import java.time.LocalDate;
import java.util.List;

@SpringBootApplication
public class TaskApiApplication {
    public static void main(String[] args) { SpringApplication.run(TaskApiApplication.class, args); }

    @Bean CommandLineRunner demoTasks(TaskRepository tasks) {
        return args -> {
            if (tasks.count() == 0) {
                TaskItem plan = new TaskItem();
                plan.setTitle("Review launch plan"); plan.setDescription("Confirm the release checklist and owners.");
                plan.setAssignee("Sample User"); plan.setStatus(TaskStatus.IN_PROGRESS);
                plan.setPriority(TaskPriority.HIGH); plan.setDueDate(LocalDate.now().plusDays(2));
                TaskItem docs = new TaskItem();
                docs.setTitle("Document API handoff"); docs.setDescription("Capture the endpoint examples for the team.");
                docs.setAssignee("Demo Teammate"); docs.setStatus(TaskStatus.TODO);
                docs.setPriority(TaskPriority.MEDIUM); docs.setDueDate(LocalDate.now().plusDays(4));
                TaskItem closeout = new TaskItem();
                closeout.setTitle("Close onboarding checklist"); closeout.setDescription("Archive the completed onboarding steps.");
                closeout.setAssignee("Sample User"); closeout.setStatus(TaskStatus.DONE);
                closeout.setPriority(TaskPriority.LOW); closeout.setDueDate(LocalDate.now().minusDays(1));
                tasks.saveAll(List.of(plan, docs, closeout));
            }
        };
    }
}
