package com.climbtraining.auth;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.climbtraining.common.error.ApiException;
import com.climbtraining.config.SecurityConfig;
import com.climbtraining.user.SystemRole;
import com.climbtraining.user.UnitPreference;
import com.climbtraining.user.UserResponse;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AuthController.class)
@Import(SecurityConfig.class)
class AuthControllerTests {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private AuthService authService;

	@Test
	void registerReturnsCreatedWithTokens() throws Exception {
		UserResponse user = new UserResponse(1L, "sam@example.com", "Sam", "Europe/London", UnitPreference.METRIC,
				null, null, null, SystemRole.USER, false, false, Instant.now());
		given(authService.register(any())).willReturn(
				new AuthResponse("access", "Bearer", 900, "refresh", Instant.now(), user));

		mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
				{"email":"sam@example.com","password":"correct horse battery","displayName":"Sam","timezone":"Europe/London"}
				"""))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.accessToken").value("access"))
			.andExpect(jsonPath("$.user.email").value("sam@example.com"));
	}

	@Test
	void registerValidationErrorsAreProblemDetails() throws Exception {
		mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
				{"email":"not-an-email","password":"short","displayName":"","timezone":"Europe/London"}
				"""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.type").value("urn:climb-training:problem:validation-failed"))
			.andExpect(jsonPath("$.errors[?(@.field == 'email')]").exists())
			.andExpect(jsonPath("$.errors[?(@.field == 'password')]").exists())
			.andExpect(jsonPath("$.errors[?(@.field == 'displayName')]").exists());
	}

	@Test
	void apiExceptionsMapToProblemType() throws Exception {
		given(authService.login(any())).willThrow(
				new ApiException(HttpStatus.UNAUTHORIZED, "invalid-credentials", "Email or password is incorrect."));

		mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
				{"email":"sam@example.com","password":"wrong password!"}
				"""))
			.andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.type").value("urn:climb-training:problem:invalid-credentials"))
			.andExpect(jsonPath("$.status").value(401));
	}

	@Test
	void passwordResetRequestIsAlwaysAccepted() throws Exception {
		mockMvc.perform(post("/api/v1/auth/password-reset/request").contentType(MediaType.APPLICATION_JSON).content("""
				{"email":"nobody@example.com"}
				"""))
			.andExpect(status().isAccepted());
		verify(authService).requestPasswordReset("nobody@example.com");
	}

	@Test
	void resendVerificationUsesTokenSubject() throws Exception {
		mockMvc.perform(post("/api/v1/auth/resend-verification").with(jwt().jwt(j -> j.subject("7"))))
			.andExpect(status().isAccepted());
		verify(authService).resendVerification(7L);
	}

}
