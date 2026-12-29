package com.climbtraining.user;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class UserTests {

	private static final Instant NOW = Instant.parse("2026-10-16T10:00:00Z");

	private static final Duration LOCK = Duration.ofMinutes(15);

	@Test
	void emailIsNormalized() {
		User user = new User("  Sam@Example.COM ", "hash", "Sam", "Europe/London");
		assertThat(user.getEmail()).isEqualTo("sam@example.com");
	}

	@Test
	void locksAfterMaxFailedAttempts() {
		User user = new User("sam@example.com", "hash", "Sam", "Europe/London");
		for (int i = 0; i < 4; i++) {
			user.recordFailedLogin(NOW, 5, LOCK);
		}
		assertThat(user.isLocked(NOW)).isFalse();

		user.recordFailedLogin(NOW, 5, LOCK);

		assertThat(user.isLocked(NOW)).isTrue();
		assertThat(user.isLocked(NOW.plus(LOCK))).isFalse();
		assertThat(user.getFailedLoginCount()).isZero();
	}

	@Test
	void successfulLoginClearsFailures() {
		User user = new User("sam@example.com", "hash", "Sam", "Europe/London");
		user.recordFailedLogin(NOW, 5, LOCK);
		user.recordSuccessfulLogin();
		assertThat(user.getFailedLoginCount()).isZero();
		assertThat(user.getLockedUntil()).isNull();
	}

}
