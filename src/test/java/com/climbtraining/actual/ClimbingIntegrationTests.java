package com.climbtraining.actual;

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
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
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
class ClimbingIntegrationTests {

	private static final String PROBLEM = "urn:climb-training:problem:";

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
	void climbsKeepTheirGradeAndDisplayInThePreferredSystem() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		long font7a = gradeId(sam, "FONT", "7A");
		long french7a = gradeId(sam, "FRENCH", "7a");
		api.json(patch("/api/v1/me"), sam, "{\"preferredBoulderGradeSystem\":\"V\"}").andExpect(status().isOk());

		api.json(post("/api/v1/me/climbs"), sam, """
				{"name":"Big Mama","discipline":"BOULDER","gradeId":%d,"cragText":"Fontainebleau","project":true}
				""".formatted(font7a))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.grade.system").value("FONT"))
			.andExpect(jsonPath("$.grade.label").value("7A"))
			.andExpect(jsonPath("$.grade.display").value("V6"))
			.andExpect(jsonPath("$.project").value(true));
		// Routes have no preference set, so no display conversion.
		api.json(post("/api/v1/me/climbs"), sam, "{\"discipline\":\"SPORT\",\"gradeId\":" + french7a + "}")
			.andExpect(jsonPath("$.grade.display").doesNotExist());

		api.json(post("/api/v1/me/climbs"), sam, "{\"discipline\":\"BOULDER\",\"gradeId\":" + french7a + "}")
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "grade-discipline-mismatch"));
		api.json(post("/api/v1/me/climbs"), sam, """
				{"discipline":"SPORT","gradeId":%d,"boardType":"KILTER"}""".formatted(french7a))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "board-fields-not-allowed"));
		api.json(post("/api/v1/me/climbs"), sam, """
				{"discipline":"BOARD","gradeId":%d,"boardType":"KILTER","boardAngleDeg":40}""".formatted(font7a))
			.andExpect(status().isCreated());

		api.perform(get("/api/v1/me/climbs").param("project", "true"), sam)
			.andExpect(jsonPath("$.total").value(1))
			.andExpect(jsonPath("$.items[0].name").value("Big Mama"));
		api.perform(get("/api/v1/me/climbs").param("q", "fontaine"), sam).andExpect(jsonPath("$.total").value(1));
		api.perform(get("/api/v1/me/climbs").param("discipline", "SPORT"), sam).andExpect(jsonPath("$.total").value(1));
		api.perform(get("/api/v1/me/climbs"), sam).andExpect(jsonPath("$.total").value(3));
	}

	@Test
	void attemptsAreLoggedOnActualSessionsAndSendsMarkTheClimb() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser kim = api.verifiedUser("Kim");
		long v5 = gradeId(sam, "V", "V5");
		long v7 = gradeId(sam, "V", "V7");
		Instant startedAt = Instant.now().minus(2, ChronoUnit.HOURS).truncatedTo(ChronoUnit.SECONDS);
		long actualId = logSession(sam, startedAt);

		String withClimbing = body(api.json(put("/api/v1/actual-sessions/" + actualId + "/climbing"), sam,
				"{\"disciplineFocus\":\"BOULDER\",\"notes\":\"Limit day\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.climbing.disciplineFocus").value("BOULDER"))
			.andExpect(jsonPath("$.climbing.attemptCount").value(0)));
		long climbingId = id(withClimbing, "$.climbing.id");
		String attempts = "/api/v1/climbing-sessions/" + climbingId + "/attempts";

		// A new project, named inline, then worked and sent.
		String first = body(api.json(post(attempts), sam, """
				{"climb":{"name":"The Roof","discipline":"BOULDER","gradeId":%d,"project":true},
				 "style":"WORKING","result":"HIGHPOINT","highpointPct":80,"restBeforeSeconds":180}
				""".formatted(v7))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.climbing.attempts[0].attemptNumber").value(1))
			.andExpect(jsonPath("$.climbing.attempts[0].climb.name").value("The Roof"))
			.andExpect(jsonPath("$.climbing.attempts[0].highpointPct").value(80)));
		long roof = id(first, "$.climbing.attempts[0].climb.id");
		api.json(post(attempts), sam, "{\"climbId\":" + roof + ",\"style\":\"REDPOINT\",\"result\":\"SEND\"}")
			.andExpect(jsonPath("$.climbing.attemptCount").value(2))
			.andExpect(jsonPath("$.climbing.sendCount").value(1))
			.andExpect(jsonPath("$.climbing.hardestSend.label").value("V7"));
		api.perform(get("/api/v1/me/climbs/" + roof), sam).andExpect(jsonPath("$.sentAt").value(startedAt.toString()));

		// A flash of an easier one; the hardest send stays V7. A second send doesn't move the sent date.
		String third = body(api.json(post(attempts), sam, """
				{"climb":{"discipline":"BOULDER","gradeId":%d},"style":"FLASH","result":"SEND"}""".formatted(v5))
			.andExpect(jsonPath("$.climbing.sendCount").value(2))
			.andExpect(jsonPath("$.climbing.hardestSend.label").value("V7")));
		long laterSession = logSession(sam, Instant.now().minus(30, ChronoUnit.MINUTES));
		long laterClimbing = id(body(api.json(put("/api/v1/actual-sessions/" + laterSession + "/climbing"), sam, "{}")),
				"$.climbing.id");
		api.json(post("/api/v1/climbing-sessions/" + laterClimbing + "/attempts"), sam,
				"{\"climbId\":" + roof + ",\"style\":\"REPEAT\",\"result\":\"SEND\"}").andExpect(status().isCreated());
		api.perform(get("/api/v1/me/climbs/" + roof), sam).andExpect(jsonPath("$.sentAt").value(startedAt.toString()));

		// Editing and deleting renumber and recount.
		long firstAttempt = id(third, "$.climbing.attempts[0].id");
		api.json(patch("/api/v1/attempts/" + firstAttempt), sam, "{\"notes\":\"Crux is the heel\",\"rpe\":9}")
			.andExpect(jsonPath("$.climbing.attempts[0].notes").value("Crux is the heel"))
			.andExpect(jsonPath("$.climbing.attempts[0].rpe").value(9));
		api.perform(delete("/api/v1/attempts/" + firstAttempt), sam)
			.andExpect(jsonPath("$.climbing.attemptCount").value(2))
			.andExpect(jsonPath("$.climbing.attempts[0].attemptNumber").value(1))
			.andExpect(jsonPath("$.climbing.attempts[0].result").value("SEND"));

		// Rules: one way of naming the climb, only your own climbs, only the athlete logs.
		api.json(post(attempts), sam, """
				{"climbId":%d,"climb":{"discipline":"BOULDER","gradeId":%d},"style":"FLASH","result":"SEND"}
				""".formatted(roof, v5)).andExpect(status().isBadRequest());
		long kimClimb = id(body(api.json(post("/api/v1/me/climbs"), kim,
				"{\"discipline\":\"BOULDER\",\"gradeId\":" + v5 + "}")), "$.id");
		api.json(post(attempts), sam, "{\"climbId\":" + kimClimb + ",\"style\":\"FLASH\",\"result\":\"SEND\"}")
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.type").value(PROBLEM + "climb-not-found"));
		api.json(post(attempts), kim, "{\"climbId\":" + kimClimb + ",\"style\":\"FLASH\",\"result\":\"SEND\"}")
			.andExpect(status().isNotFound());
		api.perform(get("/api/v1/me/climbs/" + roof), kim).andExpect(status().isNotFound());

		// Deleting the actual session removes its attempts but keeps the climbs.
		api.perform(delete("/api/v1/actual-sessions/" + actualId), sam).andExpect(status().isNoContent());
		api.perform(get("/api/v1/me/climbs/" + roof), sam).andExpect(status().isOk());
	}

	@Test
	void coachesSeeClimbingOnlyOnLinkedSessions() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		api.link(alex, sam);
		long v4 = gradeId(sam, "V", "V4");
		long sessionId = sessionFor(alex, sam);
		long scheduledId = id(body(api.perform(get("/api/v1/sessions/" + sessionId), sam)),
				"$.session.scheduledSessionId");

		long linked = logSession(sam, Instant.now().minus(1, ChronoUnit.MINUTES));
		api.json(post("/api/v1/actual-sessions/" + linked + "/links"), sam,
				"{\"scheduledSessionId\":" + scheduledId + "}").andExpect(status().isCreated());
		long linkedClimbing = id(body(api.json(put("/api/v1/actual-sessions/" + linked + "/climbing"), sam, "{}")),
				"$.climbing.id");
		api.json(post("/api/v1/climbing-sessions/" + linkedClimbing + "/attempts"), sam, """
				{"climb":{"discipline":"BOULDER","gradeId":%d},"style":"FLASH","result":"SEND"}""".formatted(v4));
		long unlinked = logSession(sam, Instant.now().minus(1, ChronoUnit.DAYS));
		api.json(put("/api/v1/actual-sessions/" + unlinked + "/climbing"), sam, "{}").andExpect(status().isOk());

		api.perform(get("/api/v1/actual-sessions/" + linked), alex)
			.andExpect(jsonPath("$.session.detailLevel").value("LINKED"))
			.andExpect(jsonPath("$.climbing.attempts[0].climb.grade.label").value("V4"));
		api.perform(get("/api/v1/actual-sessions/" + unlinked), alex)
			.andExpect(jsonPath("$.session.detailLevel").value("BUSY_BLOCK"))
			.andExpect(jsonPath("$.climbing").doesNotExist());
		api.json(post("/api/v1/climbing-sessions/" + linkedClimbing + "/attempts"), alex, """
				{"climb":{"discipline":"BOULDER","gradeId":%d},"style":"FLASH","result":"SEND"}""".formatted(v4))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.type").value(PROBLEM + "actuals-athlete-only"));
		api.json(put("/api/v1/actual-sessions/" + linked + "/climbing"), alex, "{}").andExpect(status().isForbidden());
	}

	private long logSession(TestUser athlete, Instant startedAt) throws Exception {
		return id(body(api.json(post("/api/v1/athletes/" + athlete.id() + "/actual-sessions"), athlete,
				"{\"startedAt\":\"" + startedAt + "\",\"locationType\":\"GYM\"}")
			.andExpect(status().isCreated())), "$.session.id");
	}

	/** A session today in a plan the coach creates for the athlete. */
	private long sessionFor(TestUser coach, TestUser athlete) throws Exception {
		long planId = id(body(api.json(post("/api/v1/athletes/" + athlete.id() + "/plans"), coach,
				"{\"name\":\"Plan\"}")), "$.plan.id");
		String phase = body(api.json(post("/api/v1/plans/" + planId + "/phases"), coach,
				"{\"type\":\"OTHER\",\"name\":\"Phase\"}"));
		String plan = body(api.json(post("/api/v1/phases/" + JsonPath.read(phase, "$.phases[0].id") + "/weeks"),
				coach, "{\"startDate\":\"" + TODAY + "\"}"));
		return id(body(api.json(post("/api/v1/weeks/" + JsonPath.read(plan, "$.phases[0].weeks[0].id") + "/sessions"),
				coach, "{\"title\":\"Limit\",\"sessionType\":\"LIMIT_BOULDERING\",\"dayOffset\":0}")
			.andExpect(status().isCreated())), "$.session.id");
	}

	private long gradeId(TestUser user, String system, String label) throws Exception {
		List<Number> systems = JsonPath.read(body(api.perform(get("/api/v1/grade-systems"), user)),
				"$[?(@.code == '" + system + "')].id");
		List<Number> ids = JsonPath.read(
				body(api.perform(get("/api/v1/grade-systems/" + systems.getFirst() + "/grades"), user)),
				"$[?(@.label == '" + label + "')].id");
		return ids.getFirst().longValue();
	}

	private static long id(String json, String path) {
		return ((Number) JsonPath.read(json, path)).longValue();
	}

}
