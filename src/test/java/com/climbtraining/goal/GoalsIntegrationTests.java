package com.climbtraining.goal;

import static com.climbtraining.support.ApiTestClient.body;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
class GoalsIntegrationTests {

	private static final String PROBLEM = "urn:climb-training:problem:";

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
	void referenceDataIsSeeded() throws Exception {
		TestUser user = api.verifiedUser("Sam");
		api.perform(get("/api/v1/adaptations"), user)
			.andExpect(jsonPath("$[?(@.code == 'FINGER_STRENGTH')]").exists());
		api.perform(get("/api/v1/grade-systems"), user)
			.andExpect(jsonPath("$[?(@.code == 'FONT' && @.scale == 'BOULDER')]").exists())
			.andExpect(jsonPath("$[?(@.code == 'FRENCH' && @.scale == 'ROUTE')]").exists());
		api.perform(get("/api/v1/grade-systems/" + systemId(user, "FRENCH") + "/grades"), user)
			.andExpect(jsonPath("$[?(@.label == '7a')].normalizedDifficulty").value(22.0))
			.andExpect(jsonPath("$[?(@.label == '8a')].normalizedDifficulty").value(28.0));
		api.perform(get("/api/v1/grade-systems/" + systemId(user, "FONT") + "/grades"), user)
			.andExpect(jsonPath("$[?(@.label == '7A')].normalizedDifficulty").value(6.0));
		api.perform(get("/api/v1/grade-systems/999999/grades"), user).andExpect(status().isNotFound());
	}

	@Test
	void preferredGradeSystemsMustMatchTheirScale() throws Exception {
		TestUser user = api.verifiedUser("Sam");
		api.json(patch("/api/v1/me"), user, "{\"preferredBoulderGradeSystem\":\"FRENCH\"}")
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "invalid-grade-system"));
		api.json(patch("/api/v1/me"), user,
				"{\"preferredBoulderGradeSystem\":\"FONT\",\"preferredRouteGradeSystem\":\"YDS\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.preferredBoulderGradeSystem").value("FONT"))
			.andExpect(jsonPath("$.preferredRouteGradeSystem").value("YDS"));
	}

	@Test
	void goalLifecycle() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		long v7 = gradeId(sam, "V", "V7");
		long french7a = gradeId(sam, "FRENCH", "7a");

		String created = body(api.json(post("/api/v1/me/goals"), sam, """
				{"title":" Climb V7 ","discipline":"BOULDER","targetGradeId":%d,"targetDate":"2027-04-12",
				 "adaptations":[{"code":"TECHNIQUE","priority":2},{"code":"FINGER_STRENGTH","priority":1}]}
				""".formatted(v7))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.title").value("Climb V7"))
			.andExpect(jsonPath("$.status").value("ACTIVE"))
			.andExpect(jsonPath("$.targetGrade.system").value("V"))
			.andExpect(jsonPath("$.targetGrade.label").value("V7"))
			.andExpect(jsonPath("$.adaptations[0].code").value("FINGER_STRENGTH"))
			.andExpect(jsonPath("$.adaptations[1].priority").value(2)));
		long id = ((Number) JsonPath.read(created, "$.id")).longValue();

		// A route grade doesn't fit a boulder goal.
		api.json(patch("/api/v1/me/goals/" + id), sam, "{\"targetGradeId\":" + french7a + "}")
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "grade-discipline-mismatch"));

		// Omitted fields are unchanged; explicit nulls clear.
		api.json(patch("/api/v1/me/goals/" + id), sam, "{\"targetDate\":null,\"status\":\"ACHIEVED\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.targetDate").doesNotExist())
			.andExpect(jsonPath("$.targetGrade.label").value("V7"))
			.andExpect(jsonPath("$.status").value("ACHIEVED"))
			.andExpect(jsonPath("$.adaptations.length()").value(2));
		api.json(patch("/api/v1/me/goals/" + id), sam, "{\"adaptations\":[{\"code\":\"POWER\",\"priority\":1}]}")
			.andExpect(jsonPath("$.adaptations.length()").value(1))
			.andExpect(jsonPath("$.adaptations[0].code").value("POWER"));

		api.perform(get("/api/v1/me/goals?status=ACHIEVED"), sam).andExpect(jsonPath("$.total").value(1));
		api.perform(get("/api/v1/me/goals?status=ACTIVE"), sam).andExpect(jsonPath("$.total").value(0));

		// Other users can't see or touch it.
		TestUser eve = api.verifiedUser("Eve");
		api.perform(get("/api/v1/me/goals/" + id), eve).andExpect(status().isNotFound());
		api.perform(delete("/api/v1/me/goals/" + id), eve).andExpect(status().isNotFound());

		api.perform(delete("/api/v1/me/goals/" + id), sam).andExpect(status().isNoContent());
		api.perform(get("/api/v1/me/goals/" + id), sam).andExpect(status().isNotFound());
	}

	@Test
	void goalValidation() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		api.json(post("/api/v1/me/goals"), sam, "{\"title\":\"\"}").andExpect(status().isBadRequest());
		api.json(post("/api/v1/me/goals"), sam,
				"{\"title\":\"x\",\"adaptations\":[{\"code\":\"POWER\",\"priority\":4}]}")
			.andExpect(status().isBadRequest());
		api.json(post("/api/v1/me/goals"), sam,
				"{\"title\":\"x\",\"adaptations\":[{\"code\":\"POWER\",\"priority\":1},{\"code\":\"POWER\",\"priority\":2}]}")
			.andExpect(jsonPath("$.type").value(PROBLEM + "duplicate-adaptation"));
		api.json(post("/api/v1/me/goals"), sam,
				"{\"title\":\"x\",\"adaptations\":[{\"code\":\"FLYING\",\"priority\":1}]}")
			.andExpect(jsonPath("$.type").value(PROBLEM + "unknown-adaptation"));
		api.json(post("/api/v1/me/goals"), sam, "{\"title\":\"x\",\"targetGradeId\":999999}")
			.andExpect(jsonPath("$.type").value(PROBLEM + "unknown-grade"));
	}

	@Test
	void eventLifecycle() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		api.json(post("/api/v1/me/events"), sam,
				"{\"name\":\"Font\",\"type\":\"TRIP\",\"startDate\":\"2027-04-19\",\"endDate\":\"2027-04-12\"}")
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "invalid-date-range"));

		String created = body(api.json(post("/api/v1/me/events"), sam, """
				{"name":"Fontainebleau trip","type":"TRIP","location":"Fontainebleau",
				 "startDate":"2027-04-12","endDate":"2027-04-19"}
				""").andExpect(status().isCreated()).andExpect(jsonPath("$.location").value("Fontainebleau")));
		long id = ((Number) JsonPath.read(created, "$.id")).longValue();
		api.json(post("/api/v1/me/events"), sam,
				"{\"name\":\"Comp\",\"type\":\"COMPETITION\",\"startDate\":\"2027-06-01\",\"endDate\":\"2027-06-01\"}")
			.andExpect(status().isCreated());

		api.perform(get("/api/v1/me/events?from=2027-04-15&to=2027-05-01"), sam)
			.andExpect(jsonPath("$.total").value(1))
			.andExpect(jsonPath("$.items[0].name").value("Fontainebleau trip"));
		api.perform(get("/api/v1/me/events"), sam).andExpect(jsonPath("$.total").value(2));

		// Moving only the start past the stored end is rejected.
		api.json(patch("/api/v1/me/events/" + id), sam, "{\"startDate\":\"2027-04-20\"}")
			.andExpect(jsonPath("$.type").value(PROBLEM + "invalid-date-range"));
		api.json(patch("/api/v1/me/events/" + id), sam, "{\"location\":null,\"endDate\":\"2027-04-21\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.location").doesNotExist())
			.andExpect(jsonPath("$.endDate").value("2027-04-21"));

		api.perform(get("/api/v1/me/events/" + id), api.verifiedUser("Eve")).andExpect(status().isNotFound());
		api.perform(delete("/api/v1/me/events/" + id), sam).andExpect(status().isNoContent());
	}

	@Test
	void onlyActiveCoachesSeeTheClientOverview() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		TestUser stranger = api.verifiedUser("Eve");
		api.json(post("/api/v1/me/goals"), sam, "{\"title\":\"Climb V7\"}").andExpect(status().isCreated());
		api.json(post("/api/v1/me/events"), sam,
				"{\"name\":\"Font\",\"type\":\"TRIP\",\"startDate\":\"2027-04-12\",\"endDate\":\"2027-04-19\"}")
			.andExpect(status().isCreated());

		api.perform(get("/api/v1/clients/" + sam.id()), alex).andExpect(status().isNotFound());
		long relationship = api.link(alex, sam);

		api.perform(get("/api/v1/clients/" + sam.id()), alex).andExpect(status().isOk())
			.andExpect(jsonPath("$.athlete.displayName").value("Sam"))
			.andExpect(jsonPath("$.athlete.timezone").value("Europe/London"))
			.andExpect(jsonPath("$.athlete.email").doesNotExist())
			.andExpect(jsonPath("$.goals[0].title").value("Climb V7"))
			.andExpect(jsonPath("$.events[0].name").value("Font"));
		api.perform(get("/api/v1/clients/" + sam.id()), stranger).andExpect(status().isNotFound());
		// The relationship is one-way: the client can't use the coach view on their coach.
		api.perform(get("/api/v1/clients/" + alex.id()), sam).andExpect(status().isNotFound());

		api.perform(post("/api/v1/relationships/" + relationship + "/end"), sam).andExpect(status().isOk());
		api.perform(get("/api/v1/clients/" + sam.id()), alex).andExpect(status().isNotFound());
	}

	private long systemId(TestUser user, String code) throws Exception {
		List<Number> ids = JsonPath.read(body(api.perform(get("/api/v1/grade-systems"), user)),
				"$[?(@.code == '" + code + "')].id");
		return ids.getFirst().longValue();
	}

	private long gradeId(TestUser user, String system, String label) throws Exception {
		List<Number> ids = JsonPath.read(
				body(api.perform(get("/api/v1/grade-systems/" + systemId(user, system) + "/grades"), user)),
				"$[?(@.label == '" + label + "')].id");
		return ids.getFirst().longValue();
	}

}
