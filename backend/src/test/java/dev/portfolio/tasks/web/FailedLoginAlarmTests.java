package dev.portfolio.tasks.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class FailedLoginAlarmTests {

    /** A clock the test moves by hand. */
    static final class StepClock extends Clock {
        Instant now = Instant.parse("2026-12-17T10:00:00Z");
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Test
    void raisesOncePerWindowWhenFailuresPassTheThreshold() {
        StepClock clock = new StepClock();
        FailedLoginAlarm alarm = new FailedLoginAlarm(3, clock);

        assertThat(alarm.record()).isFalse();
        assertThat(alarm.record()).isFalse();
        assertThat(alarm.record()).as("the third failure in the window raises it").isTrue();
        assertThat(alarm.record()).as("only once per window").isFalse();

        clock.now = clock.now.plus(FailedLoginAlarm.WINDOW);
        assertThat(alarm.record()).as("a new window starts counting again").isFalse();
        assertThat(alarm.record()).isFalse();
        assertThat(alarm.record()).isTrue();
    }

    @Test
    void staysQuietForAFewFailuresSpreadOut() {
        StepClock clock = new StepClock();
        FailedLoginAlarm alarm = new FailedLoginAlarm(3, clock);
        for (int i = 0; i < 10; i++) {
            assertThat(alarm.record()).isFalse();
            assertThat(alarm.record()).isFalse();
            clock.now = clock.now.plus(FailedLoginAlarm.WINDOW);
        }
    }
}
