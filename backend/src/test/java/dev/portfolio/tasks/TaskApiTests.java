package dev.portfolio.tasks;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest @AutoConfigureMockMvc
class TaskApiTests {
    @Autowired MockMvc mvc;
    @Autowired TaskRepository repository;
    @BeforeEach void clearDemoTasks() { repository.deleteAll(); }
    @Test void createsAndListsTasksByStatus() throws Exception {
        mvc.perform(post("/api/tasks").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Prepare release\",\"description\":\"Review checklist\",\"assignee\":\"Sample User\",\"priority\":\"HIGH\",\"status\":\"TODO\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").isNumber());
        mvc.perform(get("/api/tasks?status=TODO")).andExpect(status().isOk()).andExpect(jsonPath("$[0].title").value("Prepare release"));
    }
    @Test void rejectsBlankTaskTitle() throws Exception {
        mvc.perform(post("/api/tasks").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\" \",\"assignee\":\"Sample User\"}"))
                .andExpect(status().isBadRequest());
    }
}
