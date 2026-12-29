package com.climbtraining.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TokenGeneratorTests {

	private final TokenGenerator generator = new TokenGenerator();

	@Test
	void tokensAreUniqueAndUrlSafe() {
		String first = generator.newToken();
		String second = generator.newToken();
		assertThat(first).isNotEqualTo(second).matches("[A-Za-z0-9_-]{43}");
	}

	@Test
	void hashIsDeterministicSha256Hex() {
		assertThat(generator.hash("abc"))
			.isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
			.isEqualTo(generator.hash("abc"));
	}

}
