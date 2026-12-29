package com.climbtraining.recommendation;

import static com.climbtraining.support.ApiTestClient.body;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Testcontainers(disabledWithoutDocker = true)
class SubstitutionsIntegrationTests {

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
	void candidatesNeedTheKitTheAthleteHas() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		long maxHangs = exerciseId(sam, "max-hangs");

		// No kit at all: every finger-strength alternative needs equipment.
		api.perform(substitutions(maxHangs), sam)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.candidates.length()").value(0))
			.andExpect(jsonPath("$.reason").value("no-feasible-candidates"));

		// A lifting edge alone covers the warm-up (lifting edge or hangboard: one group); edge pick-ups also
		// need a weight, so they arrive with the kettlebell (both requirement groups met).
		api.json(post("/api/v1/me/equipment"), sam, "{\"equipment\":\"LIFTING_EDGE\",\"location\":\"PORTABLE\"}");
		api.perform(substitutions(maxHangs), sam)
			.andExpect(jsonPath("$.candidates[*].exercise.slug").value(containsInAnyOrder("hangboard-warm-up")))
			.andExpect(jsonPath("$.candidates[0].relation").value("EASIER"));
		api.json(post("/api/v1/me/equipment"), sam, "{\"equipment\":\"KETTLEBELL\",\"location\":\"HOME\"}");
		api.perform(substitutions(maxHangs), sam)
			.andExpect(jsonPath("$.candidates[0].exercise.slug").value("edge-pickups"))
			.andExpect(jsonPath("$.candidates[0].relation").value("ALTERNATIVE"))
			.andExpect(jsonPath("$.candidates[0].score").value(6))
			.andExpect(jsonPath("$.candidates[0].reasons").value(containsInAnyOrder("declared alternative variation",
					"matches PRIMARY FINGER_STRENGTH", "requires LIFTING_EDGE (available portable)",
					"requires KETTLEBELL (available at home)")))
			.andExpect(jsonPath("$.reason").doesNotExist());

		// The primary gym's hangboard opens up the hangboard protocols; a named gym overrides it.
		long gym = id(api.json(post("/api/v1/gyms").param("force", "true"), sam,
				"{\"name\":\"Board Room\",\"city\":\"Bristol " + System.nanoTime() + "\",\"country\":\"UK\"}"));
		api.json(post("/api/v1/gyms/" + gym + "/equipment"), sam, "{\"equipment\":\"HANGBOARD\"}");
		api.json(post("/api/v1/me/gyms"), sam, "{\"gymId\":" + gym + ",\"primary\":true}");
		api.perform(substitutions(maxHangs), sam)
			.andExpect(jsonPath("$.gym.name").value("Board Room"))
			.andExpect(jsonPath("$.candidates[*].exercise.slug").value(hasItem("min-edge-hangs")))
			.andExpect(jsonPath("$.candidates[*].exercise.slug").value(hasItem("repeaters")))
			.andExpect(jsonPath("$.candidates[*].exercise.slug").value(not(hasItem("max-hangs"))));
		long empty = id(api.json(post("/api/v1/gyms").param("force", "true"), sam,
				"{\"name\":\"Empty\",\"city\":\"Bristol " + System.nanoTime() + "\",\"country\":\"UK\"}"));
		api.perform(substitutions(maxHangs).param("gymId", String.valueOf(empty)), sam)
			.andExpect(jsonPath("$.candidates[*].exercise.slug")
				.value(containsInAnyOrder("edge-pickups", "hangboard-warm-up")));
	}

	@Test
	void injuriesExcludeOrDemoteAndStayPrivate() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		TestUser jo = api.verifiedUser("Jo");
		TestUser stranger = api.verifiedUser("Eve");
		api.link(alex, sam);
		api.link(jo, sam);
		long maxHangs = exerciseId(sam, "max-hangs");
		api.json(post("/api/v1/me/equipment"), sam, "{\"equipment\":\"HANGBOARD\",\"location\":\"HOME\"}");
		api.json(post("/api/v1/me/injuries"), sam, """
				{"bodyArea":"FINGER_A4","side":"LEFT","severity":3,"onsetDate":"2026-10-01","healthDataConsent":true,
				 "visibility":"SELECTED_COACHES","coachIds":[%d]}""".formatted(alex.id()));

		// HIGH load on the injured pulley is out; MODERATE load is demoted with a reason.
		String forSam = body(api.perform(substitutions(maxHangs), sam)
			.andExpect(jsonPath("$.candidates[*].exercise.slug").value(not(hasItem("min-edge-hangs"))))
			.andExpect(jsonPath("$.candidates[*].exercise.slug").value(not(hasItem("one-arm-hangs"))))
			.andExpect(jsonPath("$.candidates[*].exercise.slug").value(hasItem("repeaters"))));
		List<String> repeaterReasons = JsonPath.read(forSam,
				"$.candidates[?(@.exercise.slug == 'repeaters')].reasons[*]");
		assertThat(repeaterReasons).contains("moderate load on FINGER_A4 (active injury)");
		List<Number> repeaterScore = JsonPath.read(forSam, "$.candidates[?(@.exercise.slug == 'repeaters')].score");
		assertThat(repeaterScore.getFirst().intValue()).isEqualTo(1);

		api.perform(substitutions(maxHangs).param("athleteId", String.valueOf(sam.id())), alex)
			.andExpect(jsonPath("$.candidates[*].exercise.slug").value(not(hasItem("min-edge-hangs"))))
			.andExpect(jsonPath("$.candidates[*].reasons[*]").value(hasItem("moderate load on FINGER_A4 (active injury)")));
		// Jo can't see the injury: still filtered, but the reason doesn't reveal it.
		api.perform(substitutions(maxHangs).param("athleteId", String.valueOf(sam.id())), jo)
			.andExpect(jsonPath("$.candidates[*].exercise.slug").value(not(hasItem("min-edge-hangs"))))
			.andExpect(jsonPath("$.candidates[*].reasons[*]").value(hasItem(SubstitutionService.GENERIC_INJURY_REASON)))
			.andExpect(jsonPath("$.candidates[*].reasons[*]")
				.value(everyItem(not(containsString("FINGER_A4 (active injury)")))));

		api.perform(substitutions(maxHangs).param("athleteId", String.valueOf(sam.id())), stranger)
			.andExpect(status().isNotFound());
	}

	@Test
	void privateExercisesCountForTheirOwnerAndTheirClients() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		TestUser jo = api.verifiedUser("Jo");
		api.link(alex, sam);
		api.link(jo, sam);
		long towel = id(api.json(post("/api/v1/exercises"), alex,
				"{\"name\":\"Towel hangs " + System.nanoTime() + "\",\"category\":\"FINGER\"}"));
		api.json(put("/api/v1/exercises/" + towel + "/adaptations"), alex,
				"[{\"code\":\"FINGER_STRENGTH\",\"emphasis\":\"PRIMARY\"}]").andExpect(status().isOk());
		long maxHangs = exerciseId(sam, "max-hangs");
		String forAthlete = "$.candidates[?(@.exercise.id == " + towel + ")].reasons[*]";

		api.perform(substitutions(maxHangs).param("athleteId", String.valueOf(sam.id())), alex)
			.andExpect(jsonPath(forAthlete).value(hasItem("no equipment needed")));
		api.perform(substitutions(maxHangs), sam).andExpect(jsonPath(forAthlete).value(hasItem("no equipment needed")));
		api.perform(substitutions(maxHangs).param("athleteId", String.valueOf(sam.id())), jo)
			.andExpect(jsonPath("$.candidates[*].exercise.id").value(not(hasItem((int) towel))));
	}

	private static MockHttpServletRequestBuilder substitutions(long exerciseId) {
		return get("/api/v1/exercises/" + exerciseId + "/substitutions").param("limit", "50");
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
		return ((Number) JsonPath.read(body(result), "$.id")).longValue();
	}

}
