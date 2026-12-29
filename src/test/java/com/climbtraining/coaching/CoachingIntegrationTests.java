package com.climbtraining.coaching;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.climbtraining.TestcontainersConfiguration;
import com.climbtraining.mail.EmailMessage;
import com.climbtraining.mail.EmailSender;
import com.climbtraining.user.User;
import com.climbtraining.user.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, CoachingIntegrationTests.MailCapture.class })
@Testcontainers(disabledWithoutDocker = true)
class CoachingIntegrationTests {

	private static final String PROBLEM = "urn:climb-training:problem:";

	private static final Pattern CODE = Pattern.compile("token=([A-Za-z0-9_-]+)");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private TransactionTemplate tx;

	@Autowired
	private RecordingEmailSender mail;

	@Test
	void coachInvitesExistingUserWhoAccepts() throws Exception {
		TestUser coach = verifiedUser("Alex");
		TestUser athlete = verifiedUser("Sam");
		becomeCoach(coach);

		long inviteId = inviteByEmail(coach, "COACH_TO_CLIENT", athlete.email.toUpperCase())
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.status").value("PENDING"))
			.andExpect(jsonPath("$.code").doesNotExist())
			.andReturn()
			.getResponse()
			.getContentAsString()
			.transform(body -> ((Number) JsonPath.read(body, "$.id")).longValue());

		awaitEmail(athlete.email, "Alex has invited you to be their client");
		perform(get("/api/v1/invites?direction=incoming"), athlete).andExpect(jsonPath("$.total").value(1))
			.andExpect(jsonPath("$.items[0].inviter.displayName").value("Alex"));
		perform(get("/api/v1/invites?direction=outgoing"), coach).andExpect(jsonPath("$.total").value(1));

		// Only the invitee can accept; strangers can't see it at all.
		perform(post("/api/v1/invites/" + inviteId + "/accept"), coach).andExpect(status().isForbidden());
		perform(post("/api/v1/invites/" + inviteId + "/accept"), verifiedUser("Eve"))
			.andExpect(status().isNotFound());

		perform(post("/api/v1/invites/" + inviteId + "/accept"), athlete).andExpect(status().isOk())
			.andExpect(jsonPath("$.user.displayName").value("Alex"))
			.andExpect(jsonPath("$.role").value("COACH"))
			.andExpect(jsonPath("$.status").value("ACTIVE"));
		perform(post("/api/v1/invites/" + inviteId + "/accept"), athlete).andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(PROBLEM + "invite-not-pending"));

		perform(get("/api/v1/me/coaches"), athlete).andExpect(jsonPath("$.total").value(1));
		perform(get("/api/v1/me/clients"), coach).andExpect(jsonPath("$.items[0].user.displayName").value("Sam"))
			.andExpect(jsonPath("$.items[0].role").value("CLIENT"));

		// Already coaching: a second invite is rejected, and the profile can't be removed.
		inviteByEmail(coach, "COACH_TO_CLIENT", athlete.email).andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(PROBLEM + "relationship-exists"));
		perform(delete("/api/v1/me/coach-profile"), coach).andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(PROBLEM + "coach-has-active-clients"));
	}

	@Test
	void eitherPartyCanEndAndRelinkingCreatesANewRelationship() throws Exception {
		TestUser coach = verifiedUser("Alex");
		TestUser athlete = verifiedUser("Sam");
		becomeCoach(coach);
		long first = link(coach, athlete);

		perform(post("/api/v1/relationships/" + first + "/end"), verifiedUser("Eve")).andExpect(status().isNotFound());
		perform(post("/api/v1/relationships/" + first + "/end"), athlete).andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("ENDED"))
			.andExpect(jsonPath("$.endedAt").exists());
		perform(post("/api/v1/relationships/" + first + "/end"), coach).andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(PROBLEM + "relationship-ended"));
		perform(get("/api/v1/me/clients"), coach).andExpect(jsonPath("$.total").value(0));

		long second = link(coach, athlete);
		assertThat(second).isNotEqualTo(first);
		perform(delete("/api/v1/me/coach-profile"), coach).andExpect(status().isConflict());
	}

	@Test
	void athleteSharesCodeThatACoachRedeems() throws Exception {
		TestUser athlete = verifiedUser("Sam");
		TestUser notACoach = verifiedUser("Jo");
		String code = JsonPath.read(perform(post("/api/v1/invites").contentType(MediaType.APPLICATION_JSON)
			.content("{\"direction\":\"CLIENT_TO_COACH\"}"), athlete)
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString(), "$.code");

		redeem(athlete, code).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "cannot-invite-self"));
		redeem(notACoach, code).andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(PROBLEM + "coach-profile-required"));

		becomeCoach(notACoach);
		redeem(notACoach, code).andExpect(status().isOk()).andExpect(jsonPath("$.role").value("CLIENT"));
		// Single use.
		redeem(verifiedUser("Kim"), code).andExpect(status().isConflict());
		redeem(athlete, "not-a-real-code").andExpect(status().isNotFound());
	}

	@Test
	void inviteToEmailWithoutAccountIsEmailedACode() throws Exception {
		TestUser coach = verifiedUser("Alex");
		becomeCoach(coach);
		String newcomer = uniqueEmail();

		inviteByEmail(coach, "COACH_TO_CLIENT", newcomer).andExpect(status().isCreated())
			.andExpect(jsonPath("$.code").doesNotExist());
		inviteByEmail(coach, "COACH_TO_CLIENT", newcomer).andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(PROBLEM + "invite-pending"));
		String code = codeFrom(awaitEmail(newcomer, "Create an account with this email address"));

		// After registering with that address the invite shows up, but only once the email is verified.
		TestUser registered = register("Newcomer", newcomer);
		perform(get("/api/v1/invites?direction=incoming"), registered).andExpect(jsonPath("$.total").value(0));
		verify(registered);
		perform(get("/api/v1/invites?direction=incoming"), registered).andExpect(jsonPath("$.total").value(1));

		redeem(registered, code).andExpect(status().isOk()).andExpect(jsonPath("$.user.displayName").value("Alex"));
	}

	@Test
	void inviteRulesAndRevocation() throws Exception {
		TestUser unverified = register("Unverified", uniqueEmail());
		perform(post("/api/v1/invites").contentType(MediaType.APPLICATION_JSON)
			.content("{\"direction\":\"CLIENT_TO_COACH\"}"), unverified).andExpect(status().isForbidden())
			.andExpect(jsonPath("$.type").value(PROBLEM + "email-not-verified"));

		TestUser athlete = verifiedUser("Sam");
		inviteByEmail(athlete, "COACH_TO_CLIENT", uniqueEmail()).andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(PROBLEM + "coach-profile-required"));
		inviteByEmail(athlete, "CLIENT_TO_COACH", athlete.email).andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "cannot-invite-self"));

		TestUser coach = verifiedUser("Alex");
		long inviteId = ((Number) JsonPath.read(inviteByEmail(athlete, "CLIENT_TO_COACH", coach.email).andReturn()
			.getResponse()
			.getContentAsString(), "$.id")).longValue();
		perform(post("/api/v1/invites/" + inviteId + "/revoke"), coach).andExpect(status().isForbidden());
		perform(post("/api/v1/invites/" + inviteId + "/revoke"), athlete).andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("REVOKED"));
		perform(post("/api/v1/invites/" + inviteId + "/decline"), coach).andExpect(status().isConflict());
	}

	@Test
	void coachProfileLifecycle() throws Exception {
		TestUser user = verifiedUser("Alex");
		perform(get("/api/v1/me/coach-profile"), user).andExpect(status().isNotFound());
		perform(get("/api/v1/coach-specialities"), user).andExpect(jsonPath("$[?(@.code == 'FINGER_STRENGTH')]").exists());

		perform(put("/api/v1/me/coach-profile").contentType(MediaType.APPLICATION_JSON)
			.content("{\"specialities\":[\"FINGER_STRENGTH\",\"NOPE\"]}"), user)
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "unknown-speciality"));

		perform(put("/api/v1/me/coach-profile").contentType(MediaType.APPLICATION_JSON)
			.content("{\"bio\":\" Fingers \",\"acceptingClients\":false,\"specialities\":[\"BOULDERING\"]}"), user)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.bio").value("Fingers"))
			.andExpect(jsonPath("$.acceptingClients").value(false))
			.andExpect(jsonPath("$.specialities[0].code").value("BOULDERING"));
		perform(put("/api/v1/me/coach-profile").contentType(MediaType.APPLICATION_JSON)
			.content("{\"specialities\":[\"FINGER_STRENGTH\",\"MOBILITY\"]}"), user)
			.andExpect(jsonPath("$.specialities.length()").value(2))
			.andExpect(jsonPath("$.acceptingClients").value(true));

		perform(delete("/api/v1/me/coach-profile"), user).andExpect(status().isNoContent());
		perform(get("/api/v1/me/coach-profile"), user).andExpect(status().isNotFound());
	}

	private long link(TestUser coach, TestUser athlete) throws Exception {
		String invite = inviteByEmail(coach, "COACH_TO_CLIENT", athlete.email).andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		String accepted = perform(post("/api/v1/invites/" + JsonPath.read(invite, "$.id") + "/accept"), athlete)
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return ((Number) JsonPath.read(accepted, "$.id")).longValue();
	}

	private void becomeCoach(TestUser user) throws Exception {
		perform(put("/api/v1/me/coach-profile").contentType(MediaType.APPLICATION_JSON)
			.content("{\"specialities\":[\"FINGER_STRENGTH\"]}"), user).andExpect(status().isOk());
	}

	private ResultActions inviteByEmail(TestUser from, String direction, String email) throws Exception {
		return perform(post("/api/v1/invites").contentType(MediaType.APPLICATION_JSON)
			.content("{\"direction\":\"%s\",\"email\":\"%s\"}".formatted(direction, email)), from);
	}

	private ResultActions redeem(TestUser user, String code) throws Exception {
		return perform(post("/api/v1/invites/redeem").contentType(MediaType.APPLICATION_JSON)
			.content("{\"code\":\"" + code + "\"}"), user);
	}

	private ResultActions perform(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
			TestUser user) throws Exception {
		return mockMvc.perform(request.header("Authorization", "Bearer " + user.accessToken));
	}

	private TestUser verifiedUser(String name) throws Exception {
		TestUser user = register(name, uniqueEmail());
		verify(user);
		return user;
	}

	private TestUser register(String name, String email) throws Exception {
		String body = mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"email":"%s","password":"correct horse battery","displayName":"%s","timezone":"Europe/London"}
					""".formatted(email, name)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return new TestUser(email, JsonPath.read(body, "$.accessToken"));
	}

	private void verify(TestUser user) {
		tx.executeWithoutResult(status -> users.findByEmail(user.email).orElseThrow().markEmailVerified(Instant.now()));
	}

	/** Emails are sent asynchronously after commit, so poll briefly. */
	private EmailMessage awaitEmail(String to, String containing) throws InterruptedException {
		Instant deadline = Instant.now().plus(Duration.ofSeconds(5));
		while (Instant.now().isBefore(deadline)) {
			for (EmailMessage message : mail.sent) {
				if (message.to().equals(to) && message.body().contains(containing)) {
					return message;
				}
			}
			Thread.sleep(50);
		}
		throw new AssertionError("No email containing '" + containing + "' was sent to " + to);
	}

	private static String codeFrom(EmailMessage message) {
		Matcher matcher = CODE.matcher(message.body());
		assertThat(matcher.find()).isTrue();
		return matcher.group(1);
	}

	private static String uniqueEmail() {
		return "user-" + System.nanoTime() + "@example.com";
	}

	private record TestUser(String email, String accessToken) {

		TestUser {
			email = User.normalizeEmail(email);
		}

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
		RecordingEmailSender coachingRecordingEmailSender() {
			return new RecordingEmailSender();
		}

	}

}
