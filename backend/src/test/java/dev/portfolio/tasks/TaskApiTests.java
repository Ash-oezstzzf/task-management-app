package dev.portfolio.tasks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.portfolio.tasks.support.Browser;
import dev.portfolio.tasks.task.Task;
import dev.portfolio.tasks.task.TaskPriority;
import dev.portfolio.tasks.task.TaskRepository;
import dev.portfolio.tasks.task.TaskStatus;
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
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class TaskApiTests {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired MockMvc mvc;
    @Autowired TaskRepository repository;
    @Autowired MeterRegistry metrics;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    Browser browser;

    @BeforeEach
    void signUpOnAnEmptyBoard() throws Exception {
        repository.deleteAll();
        browser = new Browser(mvc).open();
        browser.register("test-" + UUID.randomUUID() + "@example.test", "correct-horse-battery").andExpect(status().isCreated());
    }

    private String createTask(String json) throws Exception {
        String body = browser.perform(post("/api/tasks").content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JSON.readTree(body).get("id").asString();
    }

    @Test
    void createsAndListsTasksByStatus() throws Exception {
        createTask("{\"title\":\"Prepare release\",\"description\":\"Review checklist\",\"assignee\":\"Sample User\",\"priority\":\"HIGH\",\"status\":\"TODO\"}");
        browser.perform(get("/api/tasks?status=TODO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Prepare release"))
                .andExpect(jsonPath("$[0].priority").value("HIGH"));
        browser.perform(get("/api/tasks?status=DONE")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void responsesExposeThePublicIdButNotTheDatabaseKey() throws Exception {
        String id = createTask("{\"title\":\"Shape\",\"assignee\":\"Sample User\"}");
        browser.perform(get("/api/tasks/" + id))
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.priority").value("MEDIUM"))
                .andExpect(jsonPath("$.databaseId").doesNotExist())
                .andExpect(jsonPath("$.publicId").doesNotExist());
    }

    @Test
    void replacesMovesAndDeletesATask() throws Exception {
        String id = createTask("{\"title\":\"Draft\",\"assignee\":\"Sample User\"}");
        browser.perform(put("/api/tasks/" + id)
                        .content("{\"title\":\"Final\",\"assignee\":\"Demo Teammate\",\"priority\":\"LOW\",\"dueDate\":\"2030-01-31\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Final"))
                .andExpect(jsonPath("$.dueDate").value("2030-01-31"));
        browser.perform(patch("/api/tasks/" + id + "/status").content("{\"status\":\"DONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));
        browser.perform(patch("/api/tasks/" + id + "/status").content("{}")).andExpect(status().isBadRequest());
        browser.perform(delete("/api/tasks/" + id)).andExpect(status().isNoContent());
        browser.perform(get("/api/tasks/" + id)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Task not found"));
    }

    @Test
    void rejectsBlankOrTooLongTextAndUnknownValues() throws Exception {
        browser.perform(post("/api/tasks").content("{\"title\":\" \",\"assignee\":\"Sample User\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Check the submitted fields."));
        browser.perform(post("/api/tasks").content("{\"title\":\"\\u0007\\u0000\",\"assignee\":\"Sample User\"}"))
                .andExpect(status().isBadRequest());
        browser.perform(post("/api/tasks").content("{\"title\":\"" + "x".repeat(141) + "\",\"assignee\":\"Sample User\"}"))
                .andExpect(status().isBadRequest());
        browser.perform(post("/api/tasks").content("{\"title\":\"Ok\",\"assignee\":\"A\",\"status\":\"ARCHIVED\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("The request is malformed."));
    }

    @Test
    void storesTextWithoutControlCharacters() throws Exception {
        String id = createTask("{\"title\":\"  Ship\\u0000 it \\u001b \",\"assignee\":\"Sample User\"}");
        browser.perform(get("/api/tasks/" + id)).andExpect(jsonPath("$.title").value("Ship it"));
    }

    @Test
    void onlyTheCreatorOrAnAdminMayEditOrDeleteButAnyoneMayMoveATask() throws Exception {
        String id = createTask("{\"title\":\"Mine\",\"assignee\":\"Sample User\"}");
        browser.perform(get("/api/tasks/" + id)).andExpect(jsonPath("$.canEdit").value(true));

        Browser colleague = new Browser(mvc).open();
        String colleagueEmail = "colleague-" + UUID.randomUUID() + "@example.test";
        colleague.register(colleagueEmail, "correct-horse-battery").andExpect(status().isCreated());
        colleague.perform(get("/api/tasks/" + id)).andExpect(jsonPath("$.canEdit").value(false));
        colleague.perform(delete("/api/tasks/" + id)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Only the person who created this task can change or delete it."));
        colleague.perform(put("/api/tasks/" + id).content("{\"title\":\"Hijacked\",\"assignee\":\"X\"}"))
                .andExpect(status().isForbidden());
        colleague.perform(patch("/api/tasks/" + id + "/status").content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk());

        jdbc.update("update app_users set app_role = 'ADMIN' where email = ?", colleagueEmail);
        colleague.login(colleagueEmail, "correct-horse-battery").andExpect(jsonPath("$.role").value("ADMIN"));
        colleague.perform(get("/api/tasks/" + id)).andExpect(jsonPath("$.canEdit").value(true));
        colleague.perform(delete("/api/tasks/" + id)).andExpect(status().isNoContent());
    }

    @Test
    void sampleTasksWithoutAnOwnerCannotBeDeletedByUsers() throws Exception {
        repository.save(new Task("Sample", null, "Sample User", TaskStatus.TODO, TaskPriority.LOW, null, null));
        String id = repository.findAll().get(0).getPublicId().toString();
        browser.perform(get("/api/tasks/" + id)).andExpect(jsonPath("$.canEdit").value(false));
        browser.perform(delete("/api/tasks/" + id)).andExpect(status().isForbidden());
    }

    @Test
    void countsBoardActivityInMetrics() throws Exception {
        double before = metrics.counter("taskflow.tasks.created").count();
        createTask("{\"title\":\"Measured\",\"assignee\":\"Sample User\"}");
        assertThat(metrics.counter("taskflow.tasks.created").count()).isEqualTo(before + 1);
    }

    @Test
    void standardUserCannotOpenAdminAccountList() throws Exception {
        browser.perform(get("/api/admin/accounts")).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("You do not have access to this action."));
    }

    @Test
    void apiStillRequiresSignInWhileStaticPagesArePublic() throws Exception {
        mvc.perform(get("/api/tasks")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Sign in is required."));
        mvc.perform(get("/no-such-page.js")).andExpect(status().isNotFound());
    }

    @Test
    void appRoutesServeTheAngularShellWithAFreshCspNonceButUnknownPathsStay404() throws Exception {
        java.util.Set<String> nonces = new java.util.HashSet<>();
        for (String route : new String[] {"/", "/login", "/board", "/activity", "/index.html"}) {
            var response = mvc.perform(get(route))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Cache-Control", "no-store"))
                    .andReturn().getResponse();
            String csp = response.getHeader("Content-Security-Policy");
            assertThat(csp).doesNotContain("unsafe-inline");
            String nonce = csp.replaceAll(".*'nonce-([^']+)'.*", "$1");
            assertThat(response.getContentAsString()).contains("<app-root ngCspNonce=\"" + nonce + "\">");
            nonces.add(nonce);
        }
        assertThat(nonces).hasSize(5);
        mvc.perform(get("/admin-console")).andExpect(status().isNotFound());
        mvc.perform(get("/board/../../etc/passwd")).andExpect(status().isBadRequest());
    }

    @Test
    void malformedTaskIdReturnsBadRequestAndUnknownIdReturnsNotFound() throws Exception {
        browser.perform(get("/api/tasks/not-a-uuid")).andExpect(status().isBadRequest());
        browser.perform(get("/api/tasks/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }
}
