package dev.portfolio.tasks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.portfolio.tasks.task.TaskRepository;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class TaskApiTests {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired MockMvc mvc;
    @Autowired TaskRepository repository;
    @Autowired MeterRegistry metrics;
    String token;

    @BeforeEach
    void signUpOnAnEmptyBoard() throws Exception {
        repository.deleteAll();
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"test-" + UUID.randomUUID() + "@example.test\",\"password\":\"correct-horse-battery\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        token = JSON.readTree(body).get("token").asString();
    }

    private MockHttpServletRequestBuilder signedIn(MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + token).contentType(MediaType.APPLICATION_JSON);
    }

    private String createTask(String json) throws Exception {
        String body = mvc.perform(signedIn(post("/api/tasks")).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JSON.readTree(body).get("id").asString();
    }

    @Test
    void createsAndListsTasksByStatus() throws Exception {
        createTask("{\"title\":\"Prepare release\",\"description\":\"Review checklist\",\"assignee\":\"Sample User\",\"priority\":\"HIGH\",\"status\":\"TODO\"}");
        mvc.perform(signedIn(get("/api/tasks?status=TODO")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Prepare release"))
                .andExpect(jsonPath("$[0].priority").value("HIGH"));
        mvc.perform(signedIn(get("/api/tasks?status=DONE"))).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void responsesExposeThePublicIdButNotTheDatabaseKey() throws Exception {
        String id = createTask("{\"title\":\"Shape\",\"assignee\":\"Sample User\"}");
        mvc.perform(signedIn(get("/api/tasks/" + id)))
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.databaseId").doesNotExist())
                .andExpect(jsonPath("$.publicId").doesNotExist());
    }

    @Test
    void replacesMovesAndDeletesATask() throws Exception {
        String id = createTask("{\"title\":\"Draft\",\"assignee\":\"Sample User\"}");
        mvc.perform(signedIn(put("/api/tasks/" + id))
                        .content("{\"title\":\"Final\",\"assignee\":\"Demo Teammate\",\"priority\":\"LOW\",\"dueDate\":\"2030-01-31\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Final"))
                .andExpect(jsonPath("$.dueDate").value("2030-01-31"));
        mvc.perform(signedIn(patch("/api/tasks/" + id + "/status")).content("{\"status\":\"DONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));
        mvc.perform(signedIn(patch("/api/tasks/" + id + "/status")).content("{}")).andExpect(status().isBadRequest());
        mvc.perform(signedIn(delete("/api/tasks/" + id))).andExpect(status().isNoContent());
        mvc.perform(signedIn(get("/api/tasks/" + id))).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Task not found"));
    }

    @Test
    void rejectsBlankOrTooLongTextAndUnknownValues() throws Exception {
        mvc.perform(signedIn(post("/api/tasks")).content("{\"title\":\" \",\"assignee\":\"Sample User\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Check the submitted fields."));
        mvc.perform(signedIn(post("/api/tasks")).content("{\"title\":\"\\u0007\\u0000\",\"assignee\":\"Sample User\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(signedIn(post("/api/tasks")).content("{\"title\":\"" + "x".repeat(141) + "\",\"assignee\":\"Sample User\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(signedIn(post("/api/tasks")).content("{\"title\":\"Ok\",\"assignee\":\"A\",\"status\":\"ARCHIVED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("The request is malformed."));
    }

    @Test
    void storesTextWithoutControlCharacters() throws Exception {
        String id = createTask("{\"title\":\"  Ship\\u0000 it \\u001b \",\"assignee\":\"Sample User\"}");
        mvc.perform(signedIn(get("/api/tasks/" + id))).andExpect(jsonPath("$.title").value("Ship it"));
    }

    @Test
    void countsBoardActivityInMetrics() throws Exception {
        double before = metrics.counter("taskflow.tasks.created").count();
        createTask("{\"title\":\"Measured\",\"assignee\":\"Sample User\"}");
        assertThat(metrics.counter("taskflow.tasks.created").count()).isEqualTo(before + 1);
    }

    @Test
    void standardUserCannotOpenAdminAccountList() throws Exception {
        mvc.perform(signedIn(get("/api/admin/accounts"))).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("You do not have access to this action."));
    }

    @Test
    void apiStillRequiresSignInWhileStaticPagesArePublic() throws Exception {
        mvc.perform(get("/api/tasks")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Sign in is required."));
        mvc.perform(get("/no-such-page.js")).andExpect(status().isNotFound());
    }

    @Test
    void appRoutesServeTheAngularShellButUnknownPathsStay404() throws Exception {
        for (String route : new String[] {"/login", "/board", "/activity"}) {
            mvc.perform(get(route)).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
        }
        mvc.perform(get("/admin-console")).andExpect(status().isNotFound());
        mvc.perform(get("/board/../../etc/passwd")).andExpect(status().isBadRequest());
    }

    @Test
    void malformedTaskIdReturnsBadRequestAndUnknownIdReturnsNotFound() throws Exception {
        mvc.perform(signedIn(get("/api/tasks/not-a-uuid"))).andExpect(status().isBadRequest());
        mvc.perform(signedIn(get("/api/tasks/" + UUID.randomUUID()))).andExpect(status().isNotFound());
    }
}
