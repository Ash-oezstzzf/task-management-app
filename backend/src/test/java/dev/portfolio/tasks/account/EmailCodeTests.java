package dev.portfolio.tasks.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.portfolio.tasks.support.Browser;
import dev.portfolio.tasks.support.MailTestConfig;
import dev.portfolio.tasks.support.MailTestConfig.RecordingMailer;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Sign-up confirmation and password reset with emailed codes (a mail provider is configured). */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:email-codes;DB_CLOSE_DELAY=-1")
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import(MailTestConfig.class)
class EmailCodeTests {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String NEW_PASSWORD = "a-brand-new-passphrase";

    @Autowired MockMvc mvc;
    @Autowired RecordingMailer mailer;
    @Autowired AppUserRepository users;
    @Autowired AccountEmails accountEmails;
    @Autowired JdbcTemplate jdbc;

    private static String newEmail(String label) {
        return label + "-" + UUID.randomUUID() + "@example.com";
    }

    private static String codeBody(String email, String code) {
        return "{\"email\":\"" + email + "\",\"code\":\"" + code + "\"}";
    }

    private static String emailBody(String email) {
        return "{\"email\":\"" + email + "\"}";
    }

    private static String wrong(String code) {
        return code.equals("000000") ? "000001" : "000000";
    }

    private ResultActions verify(Browser browser, String email, String code) throws Exception {
        return browser.perform(post("/api/auth/verify-email").content(codeBody(email, code)));
    }

    /** A confirmed account, signed in. */
    private Browser confirmed(String email) throws Exception {
        Browser browser = new Browser(mvc).open();
        browser.register(email, PASSWORD).andExpect(status().isAccepted());
        verify(browser, email, mailer.lastCode(email)).andExpect(status().isOk());
        return browser;
    }

    @Test
    void theSignInPageLearnsThatEmailCodesAreOn() throws Exception {
        mvc.perform(get("/api/auth/human-check")).andExpect(jsonPath("$.emailCodes").value(true));
    }

    @Test
    void aNewAccountWaitsForTheEmailedCodeBeforeAnyoneCanSignIn() throws Exception {
        String email = newEmail("signup");
        Browser browser = new Browser(mvc).open();
        browser.register(email, PASSWORD)
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.verificationRequired").value(true))
                .andExpect(jsonPath("$.email").value(email));
        assertThat(browser.cookie(Browser.SESSION)).isNull();
        assertThat(mailer.to(email)).hasSize(1);
        assertThat(mailer.to(email).get(0).subject()).contains("sign-up code");

        browser.login(email, PASSWORD)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.reason").value("EMAIL_NOT_VERIFIED"));
        assertThat(mailer.to(email)).as("one code a minute at most").hasSize(1);

        String code = mailer.lastCode(email);
        verify(browser, email, wrong(code)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.reason").value("CODE_WRONG"));
        verify(browser, email, code).andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email));
        browser.perform(get("/api/auth/session")).andExpect(status().isOk());
        assertThat(users.findByEmail(email).orElseThrow().isEmailVerified()).isTrue();

        verify(new Browser(mvc).open(), email, code).andExpect(jsonPath("$.reason").value("CODE_EXPIRED"));
        new Browser(mvc).open().login(email, PASSWORD).andExpect(status().isOk());
    }

    @Test
    void fiveWrongGuessesUseTheCodeUp() throws Exception {
        String email = newEmail("guesses");
        Browser browser = new Browser(mvc).open();
        browser.register(email, PASSWORD).andExpect(status().isAccepted());
        String code = mailer.lastCode(email);
        for (int i = 1; i < EmailCodes.MAX_ATTEMPTS; i++) {
            verify(browser, email, wrong(code)).andExpect(jsonPath("$.reason").value("CODE_WRONG"));
        }
        verify(browser, email, wrong(code)).andExpect(jsonPath("$.reason").value("CODE_EXPIRED"));
        verify(browser, email, code).andExpect(status().isBadRequest()).andExpect(jsonPath("$.reason").value("CODE_EXPIRED"));
    }

    @Test
    void codesCannotBeResentWithinAMinute() throws Exception {
        String email = newEmail("resend");
        Browser browser = new Browser(mvc).open();
        browser.register(email, PASSWORD).andExpect(status().isAccepted());
        browser.perform(post("/api/auth/verify-email/resend").content(emailBody(email))).andExpect(status().isAccepted());
        assertThat(mailer.to(email)).hasSize(1);
    }

    @Test
    void forgotPasswordAnswersAlikeForUnknownAddressesAndResetsWithTheCode() throws Exception {
        String unknown = newEmail("nobody");
        Browser stranger = new Browser(mvc).open();
        stranger.perform(post("/api/auth/password/forgot").content(emailBody(unknown))).andExpect(status().isAccepted());
        assertThat(mailer.to(unknown)).isEmpty();
        stranger.perform(post("/api/auth/password/reset")
                        .content("{\"email\":\"" + unknown + "\",\"code\":\"123456\",\"password\":\"" + NEW_PASSWORD + "\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.reason").value("CODE_EXPIRED"));

        String email = newEmail("forgot");
        confirmed(email);
        Browser browser = new Browser(mvc).open();
        browser.perform(post("/api/auth/password/forgot").content(emailBody(email))).andExpect(status().isAccepted());
        assertThat(mailer.to(email).get(mailer.to(email).size() - 1).subject()).contains("password reset code");
        String code = mailer.lastCode(email);

        // A reset code is not a sign-up code.
        verify(browser, email, code).andExpect(jsonPath("$.reason").value("CODE_EXPIRED"));

        browser.perform(post("/api/auth/password/reset")
                        .content("{\"email\":\"" + email + "\",\"code\":\"" + code + "\",\"password\":\"" + NEW_PASSWORD + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(email));
        browser.perform(get("/api/auth/session")).andExpect(status().isOk());

        new Browser(mvc).open().login(email, PASSWORD).andExpect(status().isUnauthorized());
        new Browser(mvc).open().login(email, NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void throwawayAndMailLessDomainsAreRefused() throws Exception {
        Browser browser = new Browser(mvc).open();
        browser.register("someone-" + UUID.randomUUID() + "@mailinator.com", PASSWORD)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.reason").value("EMAIL_DISPOSABLE"));
        browser.register("someone-" + UUID.randomUUID() + "@" + MailTestConfig.NO_MAIL_DOMAIN, PASSWORD)
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.reason").value("EMAIL_NO_MAIL"));
    }

    @Test
    void signingUpAgainBeforeConfirmingSendsAFreshCodeInsteadOfAConflict() throws Exception {
        String email = newEmail("again");
        new Browser(mvc).open().register(email, PASSWORD).andExpect(status().isAccepted());
        jdbc.update("update email_codes set sent_at = ? where user_id = ?",
                Timestamp.from(Instant.now().minusSeconds(120)), users.findByEmail(email).orElseThrow().getId());
        new Browser(mvc).open().register(email, NEW_PASSWORD).andExpect(status().isAccepted());
        assertThat(mailer.to(email)).hasSize(2);

        Browser browser = new Browser(mvc).open();
        verify(browser, email, mailer.lastCode(email)).andExpect(status().isOk());
        new Browser(mvc).open().login(email, NEW_PASSWORD).andExpect(status().isOk());
        new Browser(mvc).open().register(email, PASSWORD).andExpect(status().isConflict());
    }

    @Test
    void signUpsNobodyConfirmsAreRemovedAfterADay() throws Exception {
        String email = newEmail("stale");
        new Browser(mvc).open().register(email, PASSWORD).andExpect(status().isAccepted());
        AppUser user = users.findByEmail(email).orElseThrow();
        String kept = newEmail("kept");
        confirmed(kept);

        jdbc.update("update app_users set created_at = ? where email in (?, ?)",
                Timestamp.from(Instant.now().minus(AccountEmails.UNVERIFIED_LIFETIME).minusSeconds(60)), email, kept);
        assertThat(accountEmails.removeUnverified()).isEqualTo(1);
        assertThat(users.findById(user.getId())).isEmpty();
        assertThat(users.findByEmail(kept)).isPresent();
    }
}
