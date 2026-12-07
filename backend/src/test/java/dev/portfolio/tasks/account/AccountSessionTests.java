package dev.portfolio.tasks.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.portfolio.tasks.support.Browser;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** Ending sessions early (sign-out, sign out everywhere, password change) and refusing breached passwords. */
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:account-sessions;DB_CLOSE_DELAY=-1")
@Import(AccountSessionTests.KnownBreaches.class)
class AccountSessionTests {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String BREACHED = "breached-password-123";

    @TestConfiguration
    static class KnownBreaches {
        /** Offline stand-in for the range API that knows exactly one breached password, plus padding lines. */
        @Bean
        @Primary
        PasswordBreaches knownBreaches() {
            String hash = PasswordBreaches.sha1(BREACHED);
            return new PasswordBreaches(true, prefix -> prefix.equals(hash.substring(0, 5))
                    ? "0000000000000000000000000000000000A:0\r\n" + hash.substring(5) + ":42\r\n"
                    : "0000000000000000000000000000000000B:0\r\n");
        }
    }

    @Autowired MockMvc mvc;
    @Autowired AppUserRepository users;
    @Autowired RevokedTokenRepository revoked;
    @Autowired AccountSessions sessions;

    private static String newEmail(String label) {
        return label + "-" + UUID.randomUUID() + "@example.test";
    }

    private Browser signedUp(String email) throws Exception {
        Browser browser = new Browser(mvc).open();
        browser.register(email, PASSWORD).andExpect(status().isCreated());
        return browser;
    }

    private Browser signedIn(String email, String password) throws Exception {
        Browser browser = new Browser(mvc).open();
        browser.login(email, password).andExpect(status().isOk());
        return browser;
    }

    private static String change(String current, String next) {
        return "{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + next + "\"}";
    }

    @Test
    void aCopiedCookieStopsWorkingOnceTheOwnerSignsOut() throws Exception {
        Browser owner = signedUp(newEmail("copy"));
        String stolen = owner.cookie(Browser.SESSION);
        mvc.perform(get("/api/tasks").cookie(new Cookie(Browser.SESSION, stolen))).andExpect(status().isOk());

        owner.perform(post("/api/auth/logout")).andExpect(status().isNoContent());

        mvc.perform(get("/api/tasks").cookie(new Cookie(Browser.SESSION, stolen))).andExpect(status().isUnauthorized());
    }

    @Test
    void signingOutOnOneDeviceKeepsTheOthers() throws Exception {
        String email = newEmail("devices");
        Browser laptop = signedUp(email);
        Browser phone = signedIn(email, PASSWORD);

        laptop.perform(post("/api/auth/logout")).andExpect(status().isNoContent());

        phone.perform(get("/api/tasks")).andExpect(status().isOk());
    }

    @Test
    void signOutEverywhereEndsEverySession() throws Exception {
        String email = newEmail("everywhere");
        Browser laptop = signedUp(email);
        Browser phone = signedIn(email, PASSWORD);

        phone.perform(post("/api/account/sign-out-everywhere")).andExpect(status().isNoContent());

        laptop.perform(get("/api/tasks")).andExpect(status().isUnauthorized());
        phone.perform(get("/api/tasks")).andExpect(status().isUnauthorized());
        signedIn(email, PASSWORD).perform(get("/api/tasks")).andExpect(status().isOk());
    }

    @Test
    void changingThePasswordEndsOtherSessionsAndKeepsThisOne() throws Exception {
        String email = newEmail("change");
        Browser laptop = signedUp(email);
        Browser phone = signedIn(email, PASSWORD);
        String next = "a-brand-new-passphrase";

        phone.perform(post("/api/account/password").content(change(PASSWORD, next)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email));

        phone.perform(get("/api/tasks")).andExpect(status().isOk());
        laptop.perform(get("/api/tasks")).andExpect(status().isUnauthorized());
        new Browser(mvc).open().login(email, PASSWORD).andExpect(status().isUnauthorized());
        signedIn(email, next);
    }

    @Test
    void aWrongCurrentPasswordChangesNothingAndCountsTowardsTheLockout() throws Exception {
        String email = newEmail("wrong-current");
        Browser browser = signedUp(email);
        for (int attempt = 1; attempt <= 5; attempt++) {
            browser.perform(post("/api/account/password").content(change("not-the-password-" + attempt, "a-brand-new-passphrase")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.reason").value("CURRENT_PASSWORD_WRONG"));
        }
        assertThat(users.findByEmail(email).orElseThrow().isLocked(Instant.now())).isTrue();
        // Locked: even the right current password is refused for now.
        browser.perform(post("/api/account/password").content(change(PASSWORD, "a-brand-new-passphrase")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void changingThePasswordNeedsASession() throws Exception {
        new Browser(mvc).open().perform(post("/api/account/password").content(change(PASSWORD, "a-brand-new-passphrase")))
                .andExpect(status().isUnauthorized());
        new Browser(mvc).open().perform(post("/api/account/sign-out-everywhere")).andExpect(status().isUnauthorized());
    }

    @Test
    void breachedPasswordsAreRefusedAtSignUpAndChange() throws Exception {
        String email = newEmail("breach");
        new Browser(mvc).open().register(email, BREACHED)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.reason").value("PASSWORD_BREACHED"));
        assertThat(users.findByEmail(email)).isEmpty();

        Browser browser = signedUp(email);
        browser.perform(post("/api/account/password").content(change(PASSWORD, BREACHED)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.reason").value("PASSWORD_BREACHED"));
        signedIn(email, PASSWORD);
    }

    @Test
    void sessionsOfDeletedAccountsEnd() throws Exception {
        String email = newEmail("deleted");
        Browser browser = signedUp(email);
        users.delete(users.findByEmail(email).orElseThrow());
        browser.perform(get("/api/tasks")).andExpect(status().isUnauthorized());
    }

    @Test
    void endedTokensAreForgottenAfterTheyExpire() throws Exception {
        Browser browser = signedUp(newEmail("cleanup"));
        browser.perform(post("/api/auth/logout")).andExpect(status().isNoContent());
        long before = revoked.count();
        assertThat(before).isPositive();
        // Nothing has expired yet, so nothing is removed.
        assertThat(sessions.removeExpiredRevocations()).isZero();
        assertThat(revoked.count()).isEqualTo(before);
    }
}
