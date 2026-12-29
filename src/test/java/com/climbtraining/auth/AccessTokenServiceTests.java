package com.climbtraining.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.climbtraining.config.SecurityConfig;
import com.climbtraining.user.User;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.test.util.ReflectionTestUtils;

class AccessTokenServiceTests {

	private static final String SECRET = Base64.getEncoder().encodeToString(new byte[32]);

	private final AuthProperties properties = new AuthProperties(SECRET, "climb-training", Duration.ofMinutes(15),
			Duration.ofDays(30), Duration.ofHours(24), Duration.ofHours(1), 5, Duration.ofMinutes(15));

	private final SecurityConfig config = new SecurityConfig();

	private final SecretKey key = invoke("jwtSigningKey", properties);

	@Test
	void issuedTokenDecodesWithSubjectAndRoles() {
		AccessTokenService service = new AccessTokenService(invoke("jwtEncoder", key), properties, Clock.systemUTC());
		User user = new User("sam@example.com", "hash", "Sam", "Europe/London");
		ReflectionTestUtils.setField(user, "id", 42L);

		Jwt jwt = decoder().decode(service.issue(user));

		assertThat(jwt.getSubject()).isEqualTo("42");
		assertThat(jwt.getClaimAsStringList("roles")).containsExactly("USER");
		assertThat(jwt.getExpiresAt()).isAfter(Instant.now());
	}

	@Test
	void expiredTokenIsRejected() {
		Clock past = Clock.fixed(Instant.now().minus(Duration.ofHours(1)), ZoneOffset.UTC);
		AccessTokenService service = new AccessTokenService(invoke("jwtEncoder", key), properties, past);
		User user = new User("sam@example.com", "hash", "Sam", "Europe/London");
		ReflectionTestUtils.setField(user, "id", 42L);

		String token = service.issue(user);

		assertThatThrownBy(() -> decoder().decode(token)).isInstanceOf(JwtException.class);
	}

	private JwtDecoder decoder() {
		return invoke("jwtDecoder", key, properties);
	}

	@SuppressWarnings("unchecked")
	private <T> T invoke(String method, Object... args) {
		return (T) ReflectionTestUtils.invokeMethod(config, method, args);
	}

}
