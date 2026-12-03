package dev.portfolio.tasks;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** What an unauthenticated visitor can reach: only the health check and the app's public pages. */
@SpringBootTest(properties = "AUTH_RATE_LIMIT_PER_MINUTE=10")
@ActiveProfiles("test")
@AutoConfigureMockMvc
class ExposureTests {

    @Autowired
    MockMvc mvc;

    @Test
    void onlyTheHealthEndpointIsPublished() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        for (String path : new String[] {"/actuator", "/actuator/info", "/actuator/env", "/actuator/metrics", "/actuator/heapdump"}) {
            mvc.perform(get(path)).andExpect(status().isNotFound());
        }
    }

    @Test
    void apiDocumentationIsOffUnlessExplicitlyEnabled() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isNotFound());
    }

    @Test
    void signInAttemptsAreRateLimitedPerClient() throws Exception {
        for (int attempt = 1; attempt <= 11; attempt++) {
            var result = mvc.perform(post("/api/auth/login")
                    .with(request -> { request.setRemoteAddr("203.0.113.77"); return request; })
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"nobody@example.test\",\"password\":\"wrong-password-123\"}"));
            if (attempt <= 10) {
                result.andExpect(status().isUnauthorized());
            } else {
                result.andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "60"));
            }
        }
    }

    @Test
    void directRequestsToTheErrorPathAreAPlainNotFound() throws Exception {
        mvc.perform(get("/error"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not found."))
                .andExpect(jsonPath("$.status").doesNotExist())
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    void everyResponseCarriesARequestId() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(header().exists("X-Request-Id"));
    }

    @Test
    void securityHeadersAreSentOnPagesAndApiResponses() throws Exception {
        for (String path : new String[] {"/login", "/api/tasks"}) {
            mvc.perform(get(path))
                    .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                    .andExpect(header().string("Permissions-Policy", containsString("camera=()")))
                    .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andExpect(header().string("X-Frame-Options", "DENY"));
        }
    }
}
