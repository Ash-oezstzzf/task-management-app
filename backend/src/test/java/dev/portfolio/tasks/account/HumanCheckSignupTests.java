package dev.portfolio.tasks.account;

import static org.assertj.core.api.Assertions.assertThat;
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

/**
 * The app with the Turnstile human check switched on: the sign-up form gets the site key, the CSP admits
 * Cloudflare's widget, and a sign-up without a token is refused before any account exists. (Token verification
 * with Cloudflare itself is covered by {@link HumanCheckTests}.)
 */
@SpringBootTest(properties = {"TURNSTILE_SITE_KEY=test-site-key", "TURNSTILE_SECRET_KEY=test-secret-key"})
@ActiveProfiles("test")
@AutoConfigureMockMvc
class HumanCheckSignupTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    AppUserRepository users;

    @Test
    void theSignUpFormGetsTheSiteKeyButNeverTheSecret() throws Exception {
        mvc.perform(get("/api/auth/human-check"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.siteKey").value("test-site-key"))
                .andExpect(jsonPath("$.secretKey").doesNotExist());
    }

    @Test
    void theContentSecurityPolicyAdmitsOnlyCloudflaresWidget() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self' https://challenges.cloudflare.com;")))
                .andExpect(header().string("Content-Security-Policy", containsString("frame-src https://challenges.cloudflare.com;")))
                .andExpect(header().string("Content-Security-Policy", containsString("connect-src 'self';")));
    }

    @Test
    void aSignUpWithoutAHumanCheckTokenIsRefused() throws Exception {
        Browser browser = new Browser(mvc).open();
        browser.perform(post("/api/auth/register")
                        .content("{\"email\":\"no-token@example.test\",\"password\":\"correct-horse-battery\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.error").value("Please complete the human check and try again."));
        assertThat(users.existsByEmail("no-token@example.test")).isFalse();
    }

    @Test
    void signInDoesNotNeedTheHumanCheck() throws Exception {
        new Browser(mvc).open().login("nobody@example.test", "wrong-password-123").andExpect(status().isUnauthorized());
    }
}
