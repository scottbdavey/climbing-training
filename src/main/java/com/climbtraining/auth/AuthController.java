package com.climbtraining.auth;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
class AuthController {

	private final AuthService authService;

	AuthController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	AuthResponse register(@Valid @RequestBody AuthRequests.Register request) {
		return authService.register(request);
	}

	@PostMapping("/login")
	AuthResponse login(@Valid @RequestBody AuthRequests.Login request) {
		return authService.login(request);
	}

	@PostMapping("/refresh")
	AuthResponse refresh(@Valid @RequestBody AuthRequests.Refresh request) {
		return authService.refresh(request.refreshToken());
	}

	@PostMapping("/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void logout(@Valid @RequestBody AuthRequests.Refresh request) {
		authService.logout(request.refreshToken());
	}

	@PostMapping("/verify-email")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void verifyEmail(@Valid @RequestBody AuthRequests.VerifyEmail request) {
		authService.verifyEmail(request.token());
	}

	@PostMapping("/resend-verification")
	@ResponseStatus(HttpStatus.ACCEPTED)
	void resendVerification(@AuthenticationPrincipal Jwt jwt) {
		authService.resendVerification(Long.valueOf(jwt.getSubject()));
	}

	@PostMapping("/password-reset/request")
	@ResponseStatus(HttpStatus.ACCEPTED)
	void requestPasswordReset(@Valid @RequestBody AuthRequests.PasswordResetRequest request) {
		authService.requestPasswordReset(request.email());
	}

	@PostMapping("/password-reset/confirm")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void confirmPasswordReset(@Valid @RequestBody AuthRequests.PasswordResetConfirm request) {
		authService.confirmPasswordReset(request.token(), request.newPassword());
	}

}
