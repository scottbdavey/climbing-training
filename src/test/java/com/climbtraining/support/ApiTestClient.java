package com.climbtraining.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.climbtraining.user.User;
import com.climbtraining.user.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

/** Helpers for integration tests that need real users, coaches and coaching relationships. */
public class ApiTestClient {

	private final MockMvc mockMvc;

	private final UserRepository users;

	private final TransactionTemplate tx;

	public ApiTestClient(MockMvc mockMvc, UserRepository users, TransactionTemplate tx) {
		this.mockMvc = mockMvc;
		this.users = users;
		this.tx = tx;
	}

	public record TestUser(Long id, String email, String accessToken) {

	}

	public ResultActions perform(MockHttpServletRequestBuilder request, TestUser user) throws Exception {
		return mockMvc.perform(request.header("Authorization", "Bearer " + user.accessToken()));
	}

	public ResultActions json(MockHttpServletRequestBuilder request, TestUser user, String body) throws Exception {
		return perform(request.contentType(MediaType.APPLICATION_JSON).content(body), user);
	}

	/** Registers a user whose email is already verified, as most coaching actions require. */
	public TestUser verifiedUser(String displayName) throws Exception {
		String email = User.normalizeEmail("user-" + System.nanoTime() + "@example.com");
		String body = mockMvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"email":"%s","password":"correct horse battery","displayName":"%s","timezone":"Europe/London"}
					""".formatted(email, displayName)))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		tx.executeWithoutResult(s -> users.findByEmail(email).orElseThrow().markEmailVerified(Instant.now()));
		return new TestUser(((Number) JsonPath.read(body, "$.user.id")).longValue(), email,
				JsonPath.read(body, "$.accessToken"));
	}

	/** Makes {@code coach} a coach (if needed) and links them to {@code athlete}; returns the relationship id. */
	public long link(TestUser coach, TestUser athlete) throws Exception {
		json(put("/api/v1/me/coach-profile"), coach, "{\"specialities\":[]}").andExpect(status().isOk());
		String invite = json(post("/api/v1/invites"), coach,
				"{\"direction\":\"COACH_TO_CLIENT\",\"email\":\"" + athlete.email() + "\"}")
			.andExpect(status().isCreated())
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

	public static String body(ResultActions result) throws Exception {
		return result.andReturn().getResponse().getContentAsString();
	}

}
