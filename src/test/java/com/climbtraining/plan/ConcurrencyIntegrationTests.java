package com.climbtraining.plan;

import static com.climbtraining.support.ApiTestClient.body;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.climbtraining.TestcontainersConfiguration;
import com.climbtraining.support.ApiTestClient;
import com.climbtraining.support.ApiTestClient.TestUser;
import com.climbtraining.user.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Clients send back the version they edited; a stale one gets {@code 409 stale-version} (SPEC §7.6). */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Testcontainers(disabledWithoutDocker = true)
class ConcurrencyIntegrationTests {

	private static final String STALE = "urn:climb-training:problem:stale-version";

	private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Europe/London"));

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
	void staleWritesAreRefusedWithTheCurrentVersion() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		String created = body(api.json(post("/api/v1/athletes/" + sam.id() + "/plans"), sam, "{\"name\":\"Plan\"}"));
		long planId = number(created, "$.plan.id");
		int loaded = (int) number(created, "$.version");

		// A structure edit elsewhere moves the version on, and its response says so.
		String withPhase = body(api.json(post("/api/v1/plans/" + planId + "/phases"), sam,
				"{\"type\":\"BASE\",\"name\":\"Base\"}"));
		int afterPhase = (int) number(withPhase, "$.version");
		assertThat(afterPhase).isGreaterThan(loaded);

		api.json(patch("/api/v1/plans/" + planId), sam, "{\"name\":\"Mine\",\"version\":" + loaded + "}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(STALE))
			.andExpect(jsonPath("$.currentVersion").value(afterPhase));
		String renamed = body(api.json(patch("/api/v1/plans/" + planId), sam,
				"{\"name\":\"Mine\",\"version\":" + afterPhase + "}").andExpect(status().isOk()));
		assertThat((int) number(renamed, "$.version")).isGreaterThan(afterPhase);
		api.json(patch("/api/v1/plans/" + planId), sam, "{\"name\":\"No check\"}").andExpect(status().isOk());

		// Sessions and their schedule entries carry their own versions.
		String plan = body(api.json(post("/api/v1/phases/" + JsonPath.read(withPhase, "$.phases[0].id") + "/weeks"),
				sam, "{\"startDate\":\"" + TODAY + "\"}"));
		String session = body(api.json(post("/api/v1/weeks/" + JsonPath.read(plan, "$.phases[0].weeks[0].id")
				+ "/sessions"), sam, "{\"title\":\"One\",\"sessionType\":\"STRENGTH\",\"dayOffset\":1}"));
		long sessionId = number(session, "$.session.id");
		int sessionVersion = (int) number(session, "$.version");
		api.json(patch("/api/v1/sessions/" + sessionId), sam,
				"{\"title\":\"Two\",\"version\":" + sessionVersion + "}").andExpect(status().isOk());
		api.json(patch("/api/v1/sessions/" + sessionId), sam,
				"{\"title\":\"Three\",\"version\":" + sessionVersion + "}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(STALE));

		String entry = body(api.perform(get("/api/v1/athletes/" + sam.id() + "/schedule")
			.param("from", TODAY.toString())
			.param("to", TODAY.plusDays(6).toString()), sam));
		long scheduledId = number(entry, "$.sessions[0].id");
		int scheduledVersion = (int) number(entry, "$.sessions[0].version");
		api.json(post("/api/v1/scheduled-sessions/" + scheduledId + "/move"), sam,
				"{\"date\":\"" + TODAY.plusDays(2) + "\",\"version\":" + scheduledVersion + "}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.version").value(scheduledVersion + 1));
		api.json(post("/api/v1/scheduled-sessions/" + scheduledId + "/move"), sam,
				"{\"date\":\"" + TODAY.plusDays(3) + "\",\"version\":" + scheduledVersion + "}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.currentVersion").value(scheduledVersion + 1));

		String actual = body(api.json(post("/api/v1/athletes/" + sam.id() + "/actual-sessions"), sam,
				"{\"startedAt\":\"" + Instant.now().minus(1, ChronoUnit.HOURS) + "\",\"locationType\":\"HOME\"}"));
		long actualId = number(actual, "$.session.id");
		int actualVersion = (int) number(actual, "$.version");
		api.json(patch("/api/v1/actual-sessions/" + actualId), sam,
				"{\"notes\":\"a\",\"version\":" + actualVersion + "}").andExpect(status().isOk());
		api.json(patch("/api/v1/actual-sessions/" + actualId), sam,
				"{\"notes\":\"b\",\"version\":" + actualVersion + "}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(STALE));
	}

	private static long number(String json, String path) {
		return ((Number) JsonPath.read(json, path)).longValue();
	}

}
