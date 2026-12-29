package com.climbtraining.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request bodies for {@link AuthController}. */
public final class AuthRequests {

	private AuthRequests() {
	}

	public record Register(@NotBlank @Email @Size(max = 320) String email,
			@NotBlank @Size(min = 12, max = 128) String password, @NotBlank @Size(max = 100) String displayName,
			@NotBlank String timezone) {

	}

	public record Login(@NotBlank String email, @NotBlank String password) {

	}

	public record Refresh(@NotBlank String refreshToken) {

	}

	public record VerifyEmail(@NotBlank String token) {

	}

	public record PasswordResetRequest(@NotBlank @Email String email) {

	}

	public record PasswordResetConfirm(@NotBlank String token, @NotBlank @Size(min = 12, max = 128) String newPassword) {

	}

}
