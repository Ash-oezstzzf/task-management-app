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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest @ActiveProfiles("test") @AutoConfigureMockMvc
class TaskApiTests {
    @Autowired MockMvc mvc;
    @Autowired TaskRepository repository;
    String token;
    @BeforeEach void clearDemoTasks() throws Exception { repository.deleteAll();MvcResult r=mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"test-"+java.util.UUID.randomUUID()+"@example.test\",\"password\":\"correct-horse-battery\"}")).andExpect(status().isCreated()).andReturn();token=com.fasterxml.jackson.databind.json.JsonMapper.builder().build().readTree(r.getResponse().getContentAsString()).get("token").asText(); }
    @Test void createsAndListsTasksByStatus() throws Exception {
        mvc.perform(post("/api/tasks").header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Prepare release\",\"description\":\"Review checklist\",\"assignee\":\"Sample User\",\"priority\":\"HIGH\",\"status\":\"TODO\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").isString());
        mvc.perform(get("/api/tasks?status=TODO").header("Authorization","Bearer "+token)).andExpect(status().isOk()).andExpect(jsonPath("$[0].title").value("Prepare release"));
    }
    @Test void rejectsBlankTaskTitle() throws Exception {
        mvc.perform(post("/api/tasks").header("Authorization","Bearer "+token).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\" \",\"assignee\":\"Sample User\"}"))
                .andExpect(status().isBadRequest());
    }
    @Test void standardUserCannotOpenAdminAccountList() throws Exception {
        mvc.perform(get("/api/admin/accounts").header("Authorization","Bearer "+token)).andExpect(status().isForbidden());
    }
    @Test void apiStillRequiresSignInWhileStaticPagesArePublic() throws Exception {
        mvc.perform(get("/api/tasks")).andExpect(status().isUnauthorized());
        mvc.perform(get("/no-such-page.js")).andExpect(status().isNotFound());
    }
    @Test void appRoutesServeTheAngularShellButUnknownPathsStay404() throws Exception {
        for (String route : new String[]{"/login", "/board", "/activity"}) {
            mvc.perform(get(route)).andExpect(status().isOk())
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl("/index.html"));
        }
        mvc.perform(get("/admin-console")).andExpect(status().isNotFound());
        mvc.perform(get("/board/../../etc/passwd")).andExpect(status().isBadRequest());
    }
    @Test void malformedTaskIdReturnsBadRequestAndUnknownIdReturnsNotFound() throws Exception {
        mvc.perform(get("/api/tasks/not-a-uuid").header("Authorization","Bearer "+token)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/tasks/"+java.util.UUID.randomUUID()).header("Authorization","Bearer "+token)).andExpect(status().isNotFound());
    }
}
