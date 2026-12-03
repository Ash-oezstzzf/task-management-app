package dev.portfolio.tasks.account;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

/** Sign-up, sign-in and the checks every bearer token must pass. */
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
class AuthTokenTests {

    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();

    @Autowired MockMvc mvc;
    @Autowired JwtEncoder encoder;
    @Autowired AppUserRepository users;

    private String register(String email, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonMapper.builder().build().readTree(body).get("token").asString();
    }

    private int statusWith(String token) throws Exception {
        return mvc.perform(get("/api/tasks").header("Authorization", "Bearer " + token)).andReturn().getResponse().getStatus();
    }

    @Test
    void registeringTwiceConflictsAndEmailsAreCaseInsensitive() throws Exception {
        String email = "Case-" + UUID.randomUUID() + "@Example.test";
        register(email, "correct-horse-battery");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email.toUpperCase() + "\",\"password\":\"another-long-password\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email.toLowerCase() + "\",\"password\":\"correct-horse-battery\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isString());
    }

    @Test
    void passwordsAreStoredAsBcryptHashes() throws Exception {
        String email = "hash-" + UUID.randomUUID() + "@example.test";
        register(email, "correct-horse-battery");
        String hash = users.findByEmail(email).orElseThrow().getPasswordHash();
        org.assertj.core.api.Assertions.assertThat(hash).startsWith("$2").doesNotContain("correct-horse-battery");
    }

    @Test
    void wrongPasswordAndUnknownEmailGetTheSameAnswer() throws Exception {
        String email = "same-" + UUID.randomUUID() + "@example.test";
        register(email, "correct-horse-battery");
        for (String candidate : new String[] {email, "nobody-" + UUID.randomUUID() + "@example.test"}) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .with(request -> { request.setRemoteAddr("198.51.100." + Math.abs(candidate.hashCode() % 200)); return request; })
                            .content("{\"email\":\"" + candidate + "\",\"password\":\"wrong-password-123\"}"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.error").value("Email or password is incorrect"));
        }
    }

    @Test
    void aValidTokenOpensTheApi() throws Exception {
        String token = register("valid-" + UUID.randomUUID() + "@example.test", "correct-horse-battery");
        org.assertj.core.api.Assertions.assertThat(statusWith(token)).isEqualTo(200);
    }

    @Test
    void tamperedUnsignedExpiredAndForeignTokensAreRejected() throws Exception {
        String token = register("forge-" + UUID.randomUUID() + "@example.test", "correct-horse-battery");
        String[] parts = token.split("\\.");

        String elevated = B64.encodeToString("{\"iss\":\"task-api\",\"sub\":\"admin@example.test\",\"role\":\"ADMIN\",\"exp\":4102444800}"
                .getBytes(StandardCharsets.UTF_8));
        String tampered = parts[0] + "." + elevated + "." + parts[2];
        String unsigned = B64.encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8)) + "." + elevated + ".";

        AppUser user = new AppUser("expired@example.test", "unused");
        Clock twoHoursAgo = Clock.fixed(Instant.now().minusSeconds(7200), ZoneOffset.UTC);
        String expired = new TokenIssuer(encoder, twoHoursAgo).issue(user);

        for (String bad : new String[] {tampered, unsigned, expired, "not-a-jwt", token + "x"}) {
            org.assertj.core.api.Assertions.assertThat(statusWith(bad)).as(bad).isEqualTo(401);
        }
    }
}
