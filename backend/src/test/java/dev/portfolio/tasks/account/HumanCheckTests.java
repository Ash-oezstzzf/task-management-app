package dev.portfolio.tasks.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** The Turnstile check against a fake Cloudflare endpoint: no network, no Cloudflare account. */
class HumanCheckTests {

    private final RestClient.Builder http = RestClient.builder();
    private final MockRestServiceServer cloudflare = MockRestServiceServer.bindTo(http).build();
    private final HumanCheck check = new HumanCheck("site-key", "secret-key", http);

    @Test
    void isOffWithoutKeysAndThenLetsEverySignUpThrough() {
        HumanCheck off = new HumanCheck("", "", RestClient.builder());
        assertThat(off.enabled()).isFalse();
        assertThat(off.siteKey()).isNull();
        assertThat(off.passes(null, "203.0.113.5")).isTrue();
        assertThat(new HumanCheck("site-key", " ", RestClient.builder()).enabled()).isFalse();
    }

    @Test
    void sendsTheTokenSecretAndClientIpToCloudflareAndAcceptsASuccess() {
        cloudflare.expect(requestTo(HumanCheck.VERIFY_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().formDataContains(java.util.Map.of(
                        "secret", "secret-key", "response", "token-from-widget", "remoteip", "203.0.113.5")))
                .andRespond(withSuccess("{\"success\":true,\"error-codes\":[]}", MediaType.APPLICATION_JSON));

        assertThat(check.passes("token-from-widget", "203.0.113.5")).isTrue();
        assertThat(check.siteKey()).isEqualTo("site-key");
        cloudflare.verify();
    }

    @Test
    void rejectsTokensCloudflareRefuses() {
        cloudflare.expect(requestTo(HumanCheck.VERIFY_URL))
                .andRespond(withSuccess("{\"success\":false,\"error-codes\":[\"timeout-or-duplicate\"]}", MediaType.APPLICATION_JSON));

        assertThat(check.passes("reused-token", "203.0.113.5")).isFalse();
    }

    @Test
    void rejectsMissingOrOversizedTokensWithoutAskingCloudflare() {
        assertThat(check.passes(null, "203.0.113.5")).isFalse();
        assertThat(check.passes(" ", "203.0.113.5")).isFalse();
        assertThat(check.passes("x".repeat(HumanCheck.MAX_TOKEN_LENGTH + 1), "203.0.113.5")).isFalse();
        cloudflare.verify();
    }

    @Test
    void failsClosedWhenCloudflareIsUnavailable() {
        cloudflare.expect(requestTo(HumanCheck.VERIFY_URL)).andRespond(withServerError());

        assertThat(check.passes("token-from-widget", "203.0.113.5")).isFalse();
    }
}
