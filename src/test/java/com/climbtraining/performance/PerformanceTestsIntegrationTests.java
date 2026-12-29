package com.climbtraining.performance;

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
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Testcontainers(disabledWithoutDocker = true)
class PerformanceTestsIntegrationTests {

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
	void athletesAndCoachesRecordTestsWithTheRightPermissions() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		TestUser jo = api.verifiedUser("Jo");
		TestUser stranger = api.verifiedUser("Eve");
		api.link(alex, sam);
		api.link(jo, sam);
		api.json(patch("/api/v1/me"), sam, "{\"bodyWeightKg\":70}");
		long maxHangs = exerciseId(sam, "max-hangs");
		String tests = "/api/v1/athletes/" + sam.id() + "/performance-tests";

		long alexTest = id(api.json(post(tests), alex, test(maxHangs, TODAY.minusDays(3), 20, 10, "22.5"))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.recordedBy.displayName").value("Alex"))
			.andExpect(jsonPath("$.bodyWeightKgAtTest").value(70)));
		api.json(post(tests), sam, """
				{"exerciseId":%d,"testedOn":"%s","loadType":"BODYWEIGHT","loadValue":10}""".formatted(maxHangs, TODAY))
			.andExpect(status().isBadRequest());
		api.json(post(tests), sam, test(maxHangs, TODAY.plusDays(1), 20, 10, "20"))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "date-in-future"));
		api.json(post(tests), stranger, test(maxHangs, TODAY, 20, 10, "20")).andExpect(status().isNotFound());

		api.perform(get(tests), jo).andExpect(jsonPath("$.length()").value(1));
		api.json(patch("/api/v1/performance-tests/" + alexTest), jo, "{\"notes\":\"no\"}")
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.type").value(PROBLEM + "not-test-recorder"));
		api.json(patch("/api/v1/performance-tests/" + alexTest), sam, "{\"notes\":\"Felt strong\"}")
			.andExpect(jsonPath("$.notes").value("Felt strong"));
		api.perform(delete("/api/v1/performance-tests/" + alexTest), stranger).andExpect(status().isNotFound());
		api.perform(delete("/api/v1/performance-tests/" + alexTest), alex).andExpect(status().isNoContent());
		api.perform(get(tests), sam).andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	void percentLoadsResolveFromTheLatestMatchingTest() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		api.link(alex, sam);
		long maxHangs = exerciseId(sam, "max-hangs");
		String tests = "/api/v1/athletes/" + sam.id() + "/performance-tests";
		api.json(post(tests), sam, test(maxHangs, TODAY.minusDays(30), 20, 10, "15")).andExpect(status().isCreated());
		long latest = id(api.json(post(tests), sam, test(maxHangs, TODAY.minusDays(2), 20, 10, "20")));
		api.json(post(tests), sam, test(maxHangs, TODAY.minusDays(1), 15, 10, "5")).andExpect(status().isCreated());

		long sessionId = session(alex, sam);
		String withPrescription = body(api.json(post("/api/v1/sessions/" + sessionId + "/prescriptions"), alex, """
				{"exerciseId":%d,"sets":2,
				 "defaults":{"reps":1,"loadType":"PERCENT_MAX","loadValue":80,"edgeMm":20,"durationSeconds":10}}
				""".formatted(maxHangs)).andExpect(status().isCreated()));
		long prescription = ((Number) JsonPath.read(withPrescription, "$.prescriptions[0].id")).longValue();

		// 80% of the latest 20 mm / 10 s test (+20 kg), not the older or the 15 mm one.
		api.perform(get("/api/v1/sessions/" + sessionId), sam)
			.andExpect(jsonPath("$.prescriptions[0].resolvedDefaults.valueKg").value(16.0))
			.andExpect(jsonPath("$.prescriptions[0].resolvedDefaults.loadType").value("ADDED_KG"))
			.andExpect(jsonPath("$.prescriptions[0].resolvedDefaults.resolvedFromTestId").value(latest))
			.andExpect(jsonPath("$.prescriptions[0].prescribedSets[1].resolved.valueKg").value(16.0));

		// No test on a 10 mm edge: unresolved with a warning. %BW needs a body weight.
		api.json(put("/api/v1/prescriptions/" + prescription + "/sets"), alex, """
				[{"dose":{"reps":1,"loadType":"PERCENT_MAX","loadValue":80,"edgeMm":10}},
				 {"dose":{"reps":5,"loadType":"PERCENT_BODYWEIGHT","loadValue":50}},
				 {"dose":{"reps":5,"loadType":"ADDED_KG","loadValue":10}}]""")
			.andExpect(jsonPath("$.prescriptions[0].prescribedSets[0].resolved.valueKg").doesNotExist())
			.andExpect(jsonPath("$.prescriptions[0].prescribedSets[0].resolved.warning").value("no-matching-test"))
			.andExpect(jsonPath("$.prescriptions[0].prescribedSets[1].resolved.warning").value("no-body-weight"))
			.andExpect(jsonPath("$.prescriptions[0].prescribedSets[2].resolved").doesNotExist());
		api.json(patch("/api/v1/me"), sam, "{\"bodyWeightKg\":68}");
		api.perform(get("/api/v1/sessions/" + sessionId), alex)
			.andExpect(jsonPath("$.prescriptions[0].prescribedSets[1].resolved.valueKg").value(34.0));
	}

	private static String test(long exerciseId, LocalDate on, int edgeMm, int seconds, String addedKg) {
		return """
				{"exerciseId":%d,"testedOn":"%s","edgeMm":%d,"durationSeconds":%d,"reps":1,
				 "loadType":"ADDED_KG","loadValue":%s}""".formatted(exerciseId, on, edgeMm, seconds, addedKg);
	}

	/** A session today in a plan the coach creates for the athlete. */
	private long session(TestUser coach, TestUser athlete) throws Exception {
		long planId = id(api.json(post("/api/v1/athletes/" + athlete.id() + "/plans"), coach, "{\"name\":\"Plan\"}"),
				"$.plan.id");
		String phase = body(api.json(post("/api/v1/plans/" + planId + "/phases"), coach,
				"{\"type\":\"STRENGTH\",\"name\":\"Max\"}"));
		String plan = body(api.json(post("/api/v1/phases/" + JsonPath.read(phase, "$.phases[0].id") + "/weeks"),
				coach, "{\"startDate\":\"" + TODAY + "\"}"));
		return id(api.json(post("/api/v1/weeks/" + JsonPath.read(plan, "$.phases[0].weeks[0].id") + "/sessions"),
				coach, "{\"title\":\"Max hangs\",\"sessionType\":\"HANGBOARD\",\"dayOffset\":0}"), "$.session.id");
	}

	private long exerciseId(TestUser user, String slug) throws Exception {
		for (int page = 0; page < 10; page++) {
			List<Number> ids = JsonPath.read(body(api.perform(get("/api/v1/exercises?size=100&page=" + page), user)),
					"$.items[?(@.slug == '" + slug + "')].id");
			if (!ids.isEmpty()) {
				return ids.getFirst().longValue();
			}
		}
		throw new AssertionError("No exercise with slug " + slug);
	}

	private static long id(ResultActions result) throws Exception {
		return id(result, "$.id");
	}

	private static long id(ResultActions result, String path) throws Exception {
		return ((Number) JsonPath.read(body(result), path)).longValue();
	}

}
