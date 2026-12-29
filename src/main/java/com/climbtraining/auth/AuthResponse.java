package com.climbtraining.auth;

import com.climbtraining.user.UserResponse;
import java.time.Instant;

/** Tokens returned by register, login and refresh. {@code expiresIn} is the access token TTL in seconds. */
public record AuthResponse(String accessToken, String tokenType, long expiresIn, String refreshToken,
		Instant refreshTokenExpiresAt, UserResponse user) {

}
