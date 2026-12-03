package dev.portfolio.tasks;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;

/**
 * Runs the app against a real PostgreSQL (same major version as production) instead of H2: the Flyway
 * migration builds the schema, Hibernate validates the entities against it, and the API works end to end.
 * Skipped automatically on machines without Docker; it always runs in CI.
 */
@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = "JWT_SECRET=postgres-integration-test-secret-32-chars")
@AutoConfigureMockMvc
class PostgresIntegrationTests {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    @Test
    void flywayBuildsTheSchemaThatHibernateValidates() {
        Integer applied = jdbc.queryForObject(
                "select count(*) from flyway_schema_history where version = '1' and success", Integer.class);
        assertThat(applied).isEqualTo(1);
        Integer indexes = jdbc.queryForObject(
                "select count(*) from pg_indexes where tablename = 'tasks' and indexname in ('idx_tasks_status','idx_tasks_assignee','idx_tasks_due_date')",
                Integer.class);
        assertThat(indexes).isEqualTo(3);
    }

    @Test
    void theApiWorksEndToEndOnPostgres() throws Exception {
        JsonMapper json = JsonMapper.builder().build();
        String auth = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"pg-" + UUID.randomUUID() + "@example.test\",\"password\":\"correct-horse-battery\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String bearer = "Bearer " + json.readTree(auth).get("token").asString();

        String created = mvc.perform(post("/api/tasks").header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"On Postgres\",\"assignee\":\"Sample User\",\"dueDate\":\"2030-05-01\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = json.readTree(created).get("id").asString();

        mvc.perform(patch("/api/tasks/" + id + "/status").header("Authorization", bearer).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/tasks?status=IN_PROGRESS").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == '" + id + "')].dueDate").value("2030-05-01"));

        String storedStatus = jdbc.queryForObject("select status from tasks where public_id = ?::uuid", String.class, id);
        assertThat(storedStatus).isEqualTo("IN_PROGRESS");
    }
}
