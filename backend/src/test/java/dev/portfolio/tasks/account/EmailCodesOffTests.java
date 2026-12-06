package dev.portfolio.tasks.account;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.portfolio.tasks.support.Browser;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** Without a mail provider, sign-up signs straight in as before and the code endpoints say they are off. */
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class EmailCodesOffTests {

    @Autowired MockMvc mvc;

    @Test
    void signUpSignsStraightInAndTheCodeEndpointsAreOff() throws Exception {
        mvc.perform(get("/api/auth/human-check")).andExpect(jsonPath("$.emailCodes").value(false));
        Browser browser = new Browser(mvc).open();
        browser.register("off-" + UUID.randomUUID() + "@example.test", "correct-horse-battery").andExpect(status().isCreated());
        browser.perform(post("/api/auth/password/forgot").content("{\"email\":\"someone@example.test\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.reason").value("EMAIL_CODES_OFF"));
    }

    @Test
    void throwawayInboxesAreRefusedEvenWithoutAMailProvider() throws Exception {
        new Browser(mvc).open().register("x-" + UUID.randomUUID() + "@sub.mailinator.com", "correct-horse-battery")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.reason").value("EMAIL_DISPOSABLE"));
    }
}
