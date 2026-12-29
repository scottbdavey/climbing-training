package com.climbtraining.injury;

import static com.climbtraining.support.ApiTestClient.body;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.climbtraining.TestcontainersConfiguration;
import com.climbtraining.support.ApiTestClient;
import com.climbtraining.support.ApiTestClient.TestUser;
import com.climbtraining.user.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Testcontainers(disabledWithoutDocker = true)
class InjuriesIntegrationTests {

	private static final String PROBLEM = "urn:climb-training:problem:";

	private static final String INJURIES = "/api/v1/me/injuries";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private TransactionTemplate tx;

	private ApiTestClient api;

	@BeforeEach
	void setUp() {
		api = new ApiTestClient(mockMvc, users, tx);
	}

	@Test
	void theFirstInjuryNeedsHealthDataConsent() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		String injury = "{\"bodyArea\":\"FINGER_A2\",\"side\":\"LEFT\",\"severity\":3,\"onsetDate\":\"2026-10-01\"}";
		api.json(post(INJURIES), sam, injury)
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "health-data-consent-required"));
		api.json(post(INJURIES), sam, injury.replace("}", ",\"healthDataConsent\":true}"))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.status").value("ACTIVE"))
			.andExpect(jsonPath("$.visibility").value("ALL_COACHES"));
		// Consent is remembered.
		long elbow = id(api.json(post(INJURIES), sam,
				"{\"bodyArea\":\"ELBOW\",\"side\":\"RIGHT\",\"severity\":2,\"onsetDate\":\"2026-09-01\"}")
			.andExpect(status().isCreated()));

		LocalDate today = LocalDate.now(ZoneId.of("Europe/London"));
		api.json(patch(INJURIES + "/" + elbow), sam, "{\"status\":\"RESOLVED\"}")
			.andExpect(jsonPath("$.resolvedDate").value(today.toString()));
		api.json(patch(INJURIES + "/" + elbow), sam, "{\"resolvedDate\":\"2026-08-01\"}")
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "invalid-dates"));
		api.perform(get(INJURIES), sam).andExpect(jsonPath("$.length()").value(2));

		TestUser kim = api.verifiedUser("Kim");
		api.perform(get(INJURIES + "/" + elbow), kim).andExpect(status().isNotFound());
		api.perform(delete(INJURIES + "/" + elbow), kim).andExpect(status().isNotFound());
		api.perform(delete(INJURIES + "/" + elbow), sam).andExpect(status().isNoContent());
		api.perform(get(INJURIES), sam).andExpect(jsonPath("$.length()").value(1));
	}

	@Test
	void restrictedInjuriesAreHiddenFromOtherCoaches() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		TestUser jo = api.verifiedUser("Jo");
		TestUser stranger = api.verifiedUser("Eve");
		api.link(alex, sam);
		api.link(jo, sam);
		api.json(post(INJURIES), sam, """
				{"bodyArea":"SHOULDER","side":"LEFT","severity":2,"onsetDate":"2026-10-01","healthDataConsent":true}
				""").andExpect(status().isCreated());
		long finger = id(api.json(post(INJURIES), sam, """
				{"bodyArea":"FINGER_A4","side":"RIGHT","severity":4,"onsetDate":"2026-10-20",
				 "visibility":"SELECTED_COACHES","coachIds":[%d],"notes":"Ring finger, pop"}
				""".formatted(alex.id()))
			.andExpect(jsonPath("$.sharedWith[0].displayName").value("Alex")));

		api.perform(get("/api/v1/clients/" + sam.id()), alex)
			.andExpect(jsonPath("$.injuries.length()").value(2))
			.andExpect(jsonPath("$.injuries[0].notes").value("Ring finger, pop"))
			.andExpect(jsonPath("$.injuries[0].visibility").doesNotExist());
		api.perform(get("/api/v1/clients/" + sam.id()), jo)
			.andExpect(jsonPath("$.injuries.length()").value(1))
			.andExpect(jsonPath("$.injuries[0].bodyArea").value("SHOULDER"));

		// Switching who can see it takes effect immediately.
		api.json(put(INJURIES + "/" + finger + "/visibility"), sam,
				"{\"visibility\":\"SELECTED_COACHES\",\"coachIds\":[" + jo.id() + "]}")
			.andExpect(jsonPath("$.sharedWith[0].displayName").value("Jo"));
		api.perform(get("/api/v1/clients/" + sam.id()), alex).andExpect(jsonPath("$.injuries.length()").value(1));
		api.perform(get("/api/v1/clients/" + sam.id()), jo).andExpect(jsonPath("$.injuries.length()").value(2));
		api.json(put(INJURIES + "/" + finger + "/visibility"), sam,
				"{\"visibility\":\"SELECTED_COACHES\",\"coachIds\":[" + stranger.id() + "]}")
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "not-your-coach"));
		api.json(put(INJURIES + "/" + finger + "/visibility"), sam, "{\"visibility\":\"ALL_COACHES\"}")
			.andExpect(jsonPath("$.sharedWith.length()").value(0));
		api.perform(get("/api/v1/clients/" + sam.id()), alex).andExpect(jsonPath("$.injuries.length()").value(2));
	}

	private static long id(org.springframework.test.web.servlet.ResultActions result) throws Exception {
		return ((Number) JsonPath.read(body(result), "$.id")).longValue();
	}

}
