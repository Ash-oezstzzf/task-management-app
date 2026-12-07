package dev.portfolio.tasks.account;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.Test;

/** The k-anonymity lookup: only a 5-character prefix leaves the server, padding is ignored, outages fail open. */
class PasswordBreachesTests {

    private static final String PASSWORD = "password1234";
    private static final String HASH = PasswordBreaches.sha1(PASSWORD);

    @Test
    void onlyTheFirstFiveHashCharactersAreSent() {
        StringBuilder sent = new StringBuilder();
        new PasswordBreaches(true, prefix -> {
            sent.append(prefix);
            return "";
        }).breached(PASSWORD);
        assertThat(sent.toString()).isEqualTo(HASH.substring(0, 5));
    }

    @Test
    void aListedSuffixIsABreachInAnyLetterCase() {
        String answer = "ABC:1\r\n" + HASH.substring(5).toLowerCase() + ":3861493\r\n";
        assertThat(new PasswordBreaches(true, prefix -> answer).breached(PASSWORD)).isTrue();
    }

    @Test
    void paddingEntriesWithACountOfZeroAreNotBreaches() {
        String answer = HASH.substring(5) + ":0\n";
        assertThat(new PasswordBreaches(true, prefix -> answer).breached(PASSWORD)).isFalse();
    }

    @Test
    void anOutageLetsThePasswordThrough() {
        assertThat(new PasswordBreaches(true, prefix -> {
            throw new IOException("timeout");
        }).breached(PASSWORD)).isFalse();
    }

    @Test
    void switchedOffItAsksNobody() {
        assertThat(new PasswordBreaches(false, prefix -> {
            throw new AssertionError("must not be called");
        }).breached(PASSWORD)).isFalse();
    }
}
