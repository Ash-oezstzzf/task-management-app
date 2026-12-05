package dev.portfolio.tasks;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.portfolio.tasks.support.Browser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** What an unauthenticated visitor can reach: only the health check and the app's public pages. */
@SpringBootTest(properties = {"AUTH_RATE_LIMIT_PER_MINUTE=10", "SIGNUP_RATE_LIMIT_PER_HOUR=3"})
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
        Browser browser = new Browser(mvc).open();
        for (int attempt = 1; attempt <= 11; attempt++) {
            var result = browser.perform(post("/api/auth/login")
                    .with(request -> { request.setRemoteAddr("203.0.113.77"); return request; })
                    .content(Browser.credentials("nobody@example.test", "wrong-password-123")));
            if (attempt <= 10) {
                result.andExpect(status().isUnauthorized());
            } else {
                result.andExpect(status().isTooManyRequests()).andExpect(header().string("Retry-After", "60"));
            }
        }
    }

    @Test
    void newAccountsAreCappedPerClientPerHour() throws Exception {
        Browser browser = new Browser(mvc).open();
        for (int attempt = 1; attempt <= 4; attempt++) {
            var result = browser.perform(post("/api/auth/register")
                    .with(request -> { request.setRemoteAddr("198.51.100.23"); return request; })
                    .content(Browser.credentials("signup-" + java.util.UUID.randomUUID() + "@example.test", "correct-horse-battery")));
            if (attempt <= 3) {
                result.andExpect(status().isCreated());
            } else {
                result.andExpect(status().isTooManyRequests());
            }
        }
    }

    @Test
    void httpsResponsesAskBrowsersToStayOnHttps() throws Exception {
        mvc.perform(get("/login").secure(true))
                .andExpect(header().string("Strict-Transport-Security", "max-age=31536000 ; includeSubDomains"));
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
                    .andExpect(header().string("Content-Security-Policy", org.hamcrest.Matchers.not(containsString("unsafe-inline"))))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                    .andExpect(header().string("X-Frame-Options", "DENY"))
                    .andExpect(header().string("Cross-Origin-Opener-Policy", "same-origin"))
                    .andExpect(header().string("Cross-Origin-Resource-Policy", "same-origin"));
        }
    }

    @Test
    void onlyTheFaviconMayBeLoadedByOtherSites() throws Exception {
        mvc.perform(get("/favicon.svg")).andExpect(header().string("Cross-Origin-Resource-Policy", "cross-origin"));
        mvc.perform(get("/actuator/health")).andExpect(header().string("Cross-Origin-Resource-Policy", "same-origin"));
    }
}
