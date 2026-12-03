package dev.portfolio.tasks.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.portfolio.tasks.support.Browser;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Sign-up, sign-in, the session cookie, CSRF protection and the checks every token must pass. */
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class AuthTokenTests {

    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final String PASSWORD = "correct-horse-battery";

    @Autowired MockMvc mvc;
    @Autowired JwtEncoder encoder;
    @Autowired AppUserRepository users;

    private static String newEmail(String label) {
        return label + "-" + UUID.randomUUID() + "@example.test";
    }

    private Browser signedUp(String email) throws Exception {
        Browser browser = new Browser(mvc).open();
        browser.register(email, PASSWORD).andExpect(status().isCreated());
        return browser;
    }

    @Test
    void theSessionIsAnHttpOnlyStrictCookieAndNeverInTheBody() throws Exception {
        Browser browser = new Browser(mvc).open();
        String email = newEmail("cookie");
        var response = browser.register(email, PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.expiresAt").isString())
                .andExpect(jsonPath("$.token").doesNotExist())
                .andReturn().getResponse();
        String setCookie = response.getHeaders(HttpHeaders.SET_COOKIE).stream()
                .filter(value -> value.startsWith(Browser.SESSION + "=")).findFirst().orElseThrow();
        assertThat(setCookie).contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/", "Max-Age=3600");
        assertThat(response.getContentAsString()).doesNotContain(browser.cookie(Browser.SESSION));

        browser.perform(get("/api/auth/session")).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email));
    }

    @Test
    void signedOutVisitorsHaveNoSession() throws Exception {
        mvc.perform(get("/api/auth/session")).andExpect(status().isNoContent());
    }

    @Test
    void stateChangingRequestsNeedTheCsrfToken() throws Exception {
        Browser browser = signedUp(newEmail("csrf"));
        Cookie session = new Cookie(Browser.SESSION, browser.cookie(Browser.SESSION));
        String task = "{\"title\":\"Forged\",\"assignee\":\"Attacker\"}";

        // A cross-site form or script has the cookie sent along, but cannot read the CSRF token.
        mvc.perform(post("/api/tasks").cookie(session).contentType(MediaType.APPLICATION_JSON).content(task))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/tasks").cookie(session, new Cookie(Browser.XSRF, browser.cookie(Browser.XSRF)))
                        .header("X-XSRF-TOKEN", "guessed-value").contentType(MediaType.APPLICATION_JSON).content(task))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(Browser.credentials(newEmail("x"), PASSWORD)))
                .andExpect(status().isForbidden());

        browser.perform(post("/api/tasks").content(task)).andExpect(status().isCreated());
    }

    @Test
    void signingOutClearsTheCookie() throws Exception {
        Browser browser = signedUp(newEmail("logout"));
        browser.perform(post("/api/auth/logout")).andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.containsString("Max-Age=0")));
        assertThat(browser.cookie(Browser.SESSION)).isNull();
        browser.perform(get("/api/tasks")).andExpect(status().isUnauthorized());
    }

    @Test
    void registeringTwiceConflictsAndEmailsAreCaseInsensitive() throws Exception {
        String email = "Case-" + UUID.randomUUID() + "@Example.test";
        signedUp(email);
        Browser other = new Browser(mvc).open();
        other.register(email.toUpperCase(), "another-long-password").andExpect(status().isConflict());
        other.login(email.toLowerCase(), PASSWORD).andExpect(status().isOk());
    }

    @Test
    void fiveWrongPasswordsLockTheAccountForAWhile() throws Exception {
        String email = newEmail("lockout");
        signedUp(email);
        Browser attacker = new Browser(mvc).open();
        for (int attempt = 1; attempt <= 5; attempt++) {
            attacker.login(email, "wrong-password-" + attempt).andExpect(status().isUnauthorized());
        }
        // Even the right password is refused while locked, with the same message as any failure.
        attacker.login(email, PASSWORD).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Email or password is incorrect"));
        assertThat(users.findByEmail(email).orElseThrow().isLocked(Instant.now())).isTrue();
    }

    @Test
    void aSuccessfulSignInResetsTheFailureCount() throws Exception {
        String email = newEmail("reset");
        signedUp(email);
        Browser browser = new Browser(mvc).open();
        for (int round = 0; round < 2; round++) {
            for (int attempt = 1; attempt <= 4; attempt++) {
                browser.login(email, "wrong-password-" + attempt).andExpect(status().isUnauthorized());
            }
            browser.login(email, PASSWORD).andExpect(status().isOk());
        }
    }

    @Test
    void signUpsThatFillTheHiddenHoneypotFieldAreRejected() throws Exception {
        String email = newEmail("bot");
        new Browser(mvc).open().perform(post("/api/auth/register")
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\",\"website\":\"http://spam.example\"}"))
                .andExpect(status().isBadRequest());
        assertThat(users.findByEmail(email)).isEmpty();
    }

    @Test
    void passwordsAreStoredAsBcryptHashes() throws Exception {
        String email = newEmail("hash");
        signedUp(email);
        assertThat(users.findByEmail(email).orElseThrow().getPasswordHash()).startsWith("$2").doesNotContain(PASSWORD);
    }

    @Test
    void wrongPasswordAndUnknownEmailGetTheSameAnswer() throws Exception {
        String email = newEmail("same");
        signedUp(email);
        Browser browser = new Browser(mvc).open();
        for (String candidate : new String[] {email, newEmail("nobody")}) {
            browser.login(candidate, "wrong-password-123")
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error").value("Email or password is incorrect"));
        }
    }

    @Test
    void tamperedUnsignedExpiredAndForeignTokensAreRejectedAndCleared() throws Exception {
        String email = newEmail("forge");
        Browser browser = signedUp(email);
        String[] parts = browser.cookie(Browser.SESSION).split("\\.");

        String elevated = B64.encodeToString("{\"iss\":\"task-api\",\"sub\":\"admin@example.test\",\"role\":\"ADMIN\",\"exp\":4102444800}"
                .getBytes(StandardCharsets.UTF_8));
        String tampered = parts[0] + "." + elevated + "." + parts[2];
        String unsigned = B64.encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8)) + "." + elevated + ".";
        Clock twoHoursAgo = Clock.fixed(Instant.now().minusSeconds(7200), ZoneOffset.UTC);
        String expired = new TokenIssuer(encoder, twoHoursAgo).issue(users.findByEmail(email).orElseThrow()).value();

        for (String bad : new String[] {tampered, unsigned, expired, "not-a-jwt"}) {
            mvc.perform(get("/api/tasks").cookie(new Cookie(Browser.SESSION, bad)))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().stringValues(HttpHeaders.SET_COOKIE,
                            org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.startsWith(Browser.SESSION + "=; Path=/; Max-Age=0"))));
        }
    }

    @Test
    void aStaleCookieNeverBlocksSigningInAgain() throws Exception {
        String email = newEmail("stale");
        Browser browser = signedUp(email);
        browser.setCookie(Browser.SESSION, "expired-or-garbage");
        browser.login(email, PASSWORD).andExpect(status().isOk());
        browser.perform(get("/api/tasks")).andExpect(status().isOk());
    }

    @Test
    void pagesIgnoreTheCookieSoAStaleOneStillLoadsTheApp() throws Exception {
        mvc.perform(get("/login").cookie(new Cookie(Browser.SESSION, "garbage"))).andExpect(status().isOk());
    }

    @Test
    void theAuthorizationHeaderIsNoLongerAccepted() throws Exception {
        Browser browser = signedUp(newEmail("header"));
        mvc.perform(get("/api/tasks").header("Authorization", "Bearer " + browser.cookie(Browser.SESSION)))
                .andExpect(status().isUnauthorized());
    }
}
