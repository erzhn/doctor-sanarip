package com.telemedicine.system;

import com.telemedicine.system.security.LoginAttempts;
import com.telemedicine.system.security.TooManyAttemptsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginAttemptsTest {

    private Instant now = Instant.parse("2026-01-01T00:00:00Z");
    private final LoginAttempts attempts = new LoginAttempts(new Clock() {
        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    });

    @Test
    void blockEndsWithTheWindow() {
        fail("ivan", LoginAttempts.MAX_PER_LOGIN);
        assertBlocked("ivan");
        now = now.plus(LoginAttempts.WINDOW).minus(Duration.ofSeconds(1));
        assertBlocked("ivan");
        now = now.plusSeconds(1);
        assertThatNoException().isThrownBy(() -> attempts.begin("ivan", "a"));
    }

    @Test
    void successClearsMistakes() {
        fail("ivan", LoginAttempts.MAX_PER_LOGIN - 1);
        attempts.begin("ivan", "a");
        attempts.succeeded("ivan", "a");
        assertThatNoException().isThrownBy(() -> fail("ivan", LoginAttempts.MAX_PER_LOGIN));
    }

    @Test
    void uncheckedPasswordIsNotCounted() {
        for (int i = 0; i < LoginAttempts.MAX_PER_ADDRESS * 2; i++) {
            attempts.begin("ivan", "a");
            attempts.notChecked("ivan", "a");
        }
        assertThatNoException().isThrownBy(() -> attempts.begin("ivan", "a"));
    }

    @Test
    void tryingManyLoginsBlocksAddress() {
        for (int i = 0; i < LoginAttempts.MAX_PER_ADDRESS; i++) {
            attempts.begin("user" + i, "a");
        }
        assertBlocked("another");
        assertThatNoException().isThrownBy(() -> attempts.begin("another", "b"));
    }

    @Test
    void blockedLoginDoesNotBlockItsNeighbours() {
        fail("ivan", LoginAttempts.MAX_PER_LOGIN);
        for (int i = 0; i < LoginAttempts.MAX_PER_ADDRESS * 2; i++) {
            assertBlocked("ivan");
        }
        assertThatNoException().isThrownBy(() -> attempts.begin("anna", "a"));
    }

    private void fail(String login, int times) {
        for (int i = 0; i < times; i++) {
            attempts.begin(login, "a");
        }
    }

    private void assertBlocked(String login) {
        assertThatThrownBy(() -> attempts.begin(login, "a")).isInstanceOf(TooManyAttemptsException.class);
    }
}
