package com.climbtraining.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.climbtraining.TestcontainersConfiguration;
import com.climbtraining.mail.EmailMessage;
import com.climbtraining.mail.EmailSender;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, AuthFlowIntegrationTests.MailCapture.class })
@Testcontainers(disabledWithoutDocker = true)
class AuthFlowIntegrationTests {

	private static final Pattern TOKEN = Pattern.compile("token=([A-Za-z0-9_-]+)");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private RecordingEmailSender mail;

	@BeforeEach
	void clearMail() {
		mail.sent.clear();
	}

	@Test
	void registerLoginRefreshAndMe() throws Exception {
		String email = uniqueEmail();
		MvcResult registered = register(email, "correct horse battery");
		String access = JsonPath.read(body(registered), "$.accessToken");
		String refresh = JsonPath.read(body(registered), "$.refreshToken");

		mockMvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + access))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.email").value(email))
			.andExpect(jsonPath("$.emailVerified").value(false));

		MvcResult refreshed = mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
			.content("{\"refreshToken\":\"" + refresh + "\"}")).andExpect(status().isOk()).andReturn();
		String rotated = JsonPath.read(body(refreshed), "$.refreshToken");
		assertThat(rotated).isNotEqualTo(refresh);

		// Reusing the old token revokes the family, so the rotated token stops working too.
		refresh(refresh).andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.type").value("urn:climb-training:problem:invalid-refresh-token"));
		refresh(rotated).andExpect(status().isUnauthorized());
	}

	@Test
	void duplicateEmailIsRejectedCaseInsensitively() throws Exception {
		String email = uniqueEmail();
		register(email, "correct horse battery");
		mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
			.content(registerBody(email.toUpperCase(), "correct horse battery")))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value("urn:climb-training:problem:email-already-registered"));
	}

	@Test
	void verifyEmailWithEmailedToken() throws Exception {
		String email = uniqueEmail();
		String access = JsonPath.read(body(register(email, "correct horse battery")), "$.accessToken");
		String token = awaitToken(email);

		mockMvc.perform(post("/api/v1/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
			.content("{\"token\":\"" + token + "\"}")).andExpect(status().isNoContent());
		mockMvc.perform(get("/api/v1/me").header("Authorization", "Bearer " + access))
			.andExpect(jsonPath("$.emailVerified").value(true));

		// Single use.
		mockMvc.perform(post("/api/v1/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
			.content("{\"token\":\"" + token + "\"}")).andExpect(status().isBadRequest());
	}

	@Test
	void passwordResetChangesPasswordAndRevokesSessions() throws Exception {
		String email = uniqueEmail();
		String refresh = JsonPath.read(body(register(email, "correct horse battery")), "$.refreshToken");
		awaitToken(email);
		mail.sent.clear();

		mockMvc.perform(post("/api/v1/auth/password-reset/request").contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\":\"" + email + "\"}")).andExpect(status().isAccepted());
		String token = awaitToken(email);

		mockMvc.perform(post("/api/v1/auth/password-reset/confirm").contentType(MediaType.APPLICATION_JSON)
			.content("{\"token\":\"" + token + "\",\"newPassword\":\"new staple battery horse\"}"))
			.andExpect(status().isNoContent());

		refresh(refresh).andExpect(status().isUnauthorized());
		login(email, "correct horse battery").andExpect(status().isUnauthorized());
		login(email, "new staple battery horse").andExpect(status().isOk());
	}

	@Test
	void passwordResetForUnknownEmailSendsNothing() throws Exception {
		mockMvc.perform(post("/api/v1/auth/password-reset/request").contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\":\"" + uniqueEmail() + "\"}")).andExpect(status().isAccepted());
		Thread.sleep(300);
		assertThat(mail.sent).isEmpty();
	}

	@Test
	void accountLocksAfterRepeatedFailures() throws Exception {
		String email = uniqueEmail();
		register(email, "correct horse battery");
		for (int i = 0; i < 5; i++) {
			login(email, "wrong password!!").andExpect(status().isUnauthorized());
		}
		// Correct password is refused while locked, with the same generic error.
		login(email, "correct horse battery").andExpect(status().isUnauthorized())
			.andExpect(jsonPath("$.type").value("urn:climb-training:problem:invalid-credentials"));
	}

	private MvcResult register(String email, String password) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
			.content(registerBody(email, password))).andExpect(status().isCreated()).andReturn();
	}

	private static String registerBody(String email, String password) {
		return """
				{"email":"%s","password":"%s","displayName":"Sam","timezone":"Europe/London"}
				""".formatted(email, password);
	}

	private org.springframework.test.web.servlet.ResultActions login(String email, String password) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
			.content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
	}

	private org.springframework.test.web.servlet.ResultActions refresh(String token) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/refresh").contentType(MediaType.APPLICATION_JSON)
			.content("{\"refreshToken\":\"" + token + "\"}"));
	}

	/** Emails are sent asynchronously after commit, so poll briefly. */
	private String awaitToken(String email) throws InterruptedException {
		Instant deadline = Instant.now().plus(Duration.ofSeconds(5));
		while (Instant.now().isBefore(deadline)) {
			for (EmailMessage message : mail.sent) {
				Matcher matcher = TOKEN.matcher(message.body());
				if (message.to().equals(email) && matcher.find()) {
					return matcher.group(1);
				}
			}
			Thread.sleep(50);
		}
		throw new AssertionError("No email with a token was sent to " + email);
	}

	private static String body(MvcResult result) throws Exception {
		return result.getResponse().getContentAsString();
	}

	private static String uniqueEmail() {
		return "user-" + System.nanoTime() + "@example.com";
	}

	static class RecordingEmailSender implements EmailSender {

		final List<EmailMessage> sent = new CopyOnWriteArrayList<>();

		@Override
		public void send(EmailMessage message) {
			sent.add(message);
		}

	}

	@TestConfiguration(proxyBeanMethods = false)
	static class MailCapture {

		@Bean
		@Primary
		RecordingEmailSender recordingEmailSender() {
			return new RecordingEmailSender();
		}

	}

}
