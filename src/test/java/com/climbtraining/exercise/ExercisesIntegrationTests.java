package com.climbtraining.exercise;

import static com.climbtraining.support.ApiTestClient.body;
import static org.assertj.core.api.Assertions.assertThat;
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
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Testcontainers(disabledWithoutDocker = true)
class ExercisesIntegrationTests {

	private static final String PROBLEM = "urn:climb-training:problem:";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository users;

	@Autowired
	private TransactionTemplate tx;

	@Autowired
	private JdbcTemplate jdbc;

	private ApiTestClient api;

	@BeforeEach
	void setUp() {
		api = new ApiTestClient(mockMvc, users, tx);
	}

	@Test
	void seededLibraryIsSearchableAndDetailed() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		api.perform(get("/api/v1/equipment"), sam).andExpect(jsonPath("$[?(@.code == 'LIFTING_EDGE')]").exists());
		// At least the 74 seeded exercises; other tests may add global ones.
		api.perform(get("/api/v1/exercises?size=100"), sam)
			.andExpect(jsonPath("$.total").value(org.hamcrest.Matchers.greaterThanOrEqualTo(74)));
		api.perform(get("/api/v1/exercises?category=FINGER"), sam)
			.andExpect(jsonPath("$.items[*].category").value(org.hamcrest.Matchers.everyItem(
					org.hamcrest.Matchers.is("FINGER"))));
		api.perform(get("/api/v1/exercises?equipment=CAMPUS_BOARD"), sam).andExpect(jsonPath("$.total").value(4));
		api.perform(get("/api/v1/exercises?equipment=TENSION_BOARD&size=100"), sam)
			.andExpect(jsonPath("$.items[?(@.slug == 'board-limit')]").exists());
		api.perform(get("/api/v1/exercises?q=HANG&adaptation=FINGER_STRENGTH"), sam)
			.andExpect(jsonPath("$.items[?(@.slug == 'max-hangs')]").exists())
			.andExpect(jsonPath("$.items[?(@.slug == 'hanging-leg-raises')]").doesNotExist());
		// LIKE wildcards in the query are literal.
		api.perform(get("/api/v1/exercises").param("q", "%"), sam).andExpect(jsonPath("$.total").value(0));

		long maxHangs = exerciseId(sam, "max-hangs");
		api.perform(get("/api/v1/exercises/" + maxHangs), sam).andExpect(status().isOk())
			.andExpect(jsonPath("$.visibility").value("GLOBAL"))
			.andExpect(jsonPath("$.owner").doesNotExist())
			.andExpect(jsonPath("$.adaptations[0].code").value("FINGER_STRENGTH"))
			.andExpect(jsonPath("$.equipment[0][*].code").value(org.hamcrest.Matchers.contains("HANGBOARD")))
			.andExpect(jsonPath("$.bodyAreas[?(@.bodyArea == 'FINGER_A2')].loadLevel").value("HIGH"))
			.andExpect(jsonPath("$.instructions[0].step").value(1))
			.andExpect(jsonPath("$.variations[?(@.slug == 'edge-pickups')].relation").value("ALTERNATIVE"));

		// Edge pick-ups need the edge AND some weight: two requirement groups.
		api.perform(get("/api/v1/exercises/" + exerciseId(sam, "edge-pickups")), sam)
			.andExpect(jsonPath("$.equipment.length()").value(2));
		// Kit variants with incomparable loads are separate exercises linked as alternatives.
		api.perform(get("/api/v1/exercises/" + exerciseId(sam, "barbell-bench-press")), sam)
			.andExpect(jsonPath("$.equipment[*][*].code").value(
					org.hamcrest.Matchers.containsInAnyOrder("BARBELL", "BENCH", "SQUAT_RACK")))
			.andExpect(jsonPath("$.variations[?(@.slug == 'dumbbell-bench-press')].relation").value("ALTERNATIVE"));
	}

	@Test
	void coachesOwnPrivateExercisesAndOnlyAdminsChangeGlobalOnes() throws Exception {
		TestUser athlete = api.verifiedUser("Sam");
		TestUser alex = coach("Alex");
		TestUser jo = coach("Jo");
		TestUser admin = admin("Admin");

		api.json(post("/api/v1/exercises"), athlete, "{\"name\":\"My drill\",\"category\":\"TECHNIQUE\"}")
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.type").value(PROBLEM + "coach-profile-required"));

		long privateId = id(api.json(post("/api/v1/exercises"), alex, """
				{"name":"Thumb crusher holds","category":"FINGER","defaultMetrics":["LOAD","DURATION"]}
				""")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.visibility").value("PRIVATE"))
			.andExpect(jsonPath("$.slug").value("thumb-crusher-holds"))
			.andExpect(jsonPath("$.owner.displayName").value("Alex"))
			.andExpect(jsonPath("$.defaultMetrics").value(org.hamcrest.Matchers.contains("LOAD", "DURATION"))));
		api.json(post("/api/v1/exercises"), alex, "{\"name\":\"Thumb crusher holds\",\"category\":\"FINGER\"}")
			.andExpect(jsonPath("$.slug").value("thumb-crusher-holds-2"));

		// Private exercises are invisible to everyone else.
		api.perform(get("/api/v1/exercises/" + privateId), jo).andExpect(status().isNotFound());
		api.json(patch("/api/v1/exercises/" + privateId), jo, "{\"name\":\"Mine now\"}")
			.andExpect(status().isNotFound());
		api.perform(get("/api/v1/exercises").param("q", "thumb crusher"), jo).andExpect(jsonPath("$.total").value(0));
		api.perform(get("/api/v1/exercises").param("q", "thumb crusher"), alex).andExpect(jsonPath("$.total").value(2));

		// Global exercises are read-only except for admins.
		long plank = exerciseId(alex, "plank");
		api.json(patch("/api/v1/exercises/" + plank), alex, "{\"name\":\"Plank!\"}")
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.type").value(PROBLEM + "exercise-forbidden"));
		api.json(patch("/api/v1/exercises/" + plank), admin, "{\"description\":null}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.description").doesNotExist())
			.andExpect(jsonPath("$.name").value("Plank"));

		api.json(post("/api/v1/exercises"), admin, "{\"name\":\"Plank\",\"category\":\"CORE\"}")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.visibility").value("GLOBAL"))
			.andExpect(jsonPath("$.slug").value("plank-2"));
	}

	@Test
	void subResourcesAreReplacedAndValidated() throws Exception {
		TestUser alex = coach("Alex");
		long id = id(api.json(post("/api/v1/exercises"), alex, "{\"name\":\"Hangboard pulls\",\"category\":\"STRENGTH\"}"));
		String base = "/api/v1/exercises/" + id;

		api.json(put(base + "/adaptations"), alex,
				"[{\"code\":\"STRENGTH\",\"emphasis\":\"SECONDARY\"},{\"code\":\"FINGER_STRENGTH\",\"emphasis\":\"PRIMARY\"}]")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.adaptations[0].code").value("FINGER_STRENGTH"));
		api.json(put(base + "/adaptations"), alex, "[{\"code\":\"FLYING\",\"emphasis\":\"PRIMARY\"}]")
			.andExpect(jsonPath("$.type").value(PROBLEM + "unknown-adaptation"));
		api.json(put(base + "/adaptations"), alex,
				"[{\"code\":\"CORE\",\"emphasis\":\"PRIMARY\"},{\"code\":\"CORE\",\"emphasis\":\"SECONDARY\"}]")
			.andExpect(jsonPath("$.type").value(PROBLEM + "duplicate-adaptation"));

		api.json(put(base + "/equipment"), alex, "{\"groups\":[[\"HANGBOARD\",\"PULL_UP_BAR\"],[\"WEIGHT_VEST\"]]}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.equipment.length()").value(2))
			.andExpect(jsonPath("$.equipment[1][0].code").value("WEIGHT_VEST"));
		api.json(put(base + "/equipment"), alex, "{\"groups\":[[\"HANGBOARD\"],[\"HANGBOARD\"]]}")
			.andExpect(jsonPath("$.type").value(PROBLEM + "duplicate-equipment"));
		api.json(put(base + "/equipment"), alex, "{\"groups\":[[]]}").andExpect(status().isBadRequest());

		api.json(put(base + "/body-areas"), alex, "[{\"bodyArea\":\"ELBOW\",\"loadLevel\":\"HIGH\"}]")
			.andExpect(jsonPath("$.bodyAreas[0].loadLevel").value("HIGH"));

		api.json(put(base + "/instructions"), alex,
				"[{\"text\":\"Hang\"},{\"text\":\"Pull\",\"cue\":\"Elbows down\",\"safetyNote\":\"Stop if it hurts\"}]")
			.andExpect(jsonPath("$.instructions[1].step").value(2))
			.andExpect(jsonPath("$.instructions[1].cue").value("Elbows down"));
		api.json(put(base + "/instructions"), alex, "[{\"text\":\"\"}]").andExpect(status().isBadRequest());

		long pullUps = exerciseId(alex, "pull-ups");
		api.json(put(base + "/variations"), alex, "[{\"exerciseId\":" + pullUps + ",\"relation\":\"EASIER\"}]")
			.andExpect(jsonPath("$.variations[0].slug").value("pull-ups"));
		api.json(put(base + "/variations"), alex, "[{\"exerciseId\":" + id + ",\"relation\":\"EASIER\"}]")
			.andExpect(jsonPath("$.type").value(PROBLEM + "self-variation"));

		// Another coach's private exercise can't be referenced, as it isn't visible.
		TestUser jo = coach("Jo");
		long josExercise = id(api.json(post("/api/v1/exercises"), jo, "{\"name\":\"Secret\",\"category\":\"CORE\"}"));
		api.json(put(base + "/variations"), alex, "[{\"exerciseId\":" + josExercise + ",\"relation\":\"HARDER\"}]")
			.andExpect(jsonPath("$.type").value(PROBLEM + "unknown-exercise"));
	}

	@Test
	void videosAreHttpsLinksWithDetectedProvider() throws Exception {
		TestUser alex = coach("Alex");
		long id = id(api.json(post("/api/v1/exercises"), alex, "{\"name\":\"Drill\",\"category\":\"TECHNIQUE\"}"));
		String base = "/api/v1/exercises/" + id;

		api.json(post(base + "/videos"), alex, "{\"url\":\"http://youtube.com/watch?v=x\"}")
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "invalid-video-url"));
		api.json(post(base + "/videos"), alex, "{\"url\":\"https://youtu.be/x\",\"startSeconds\":30,\"endSeconds\":10}")
			.andExpect(jsonPath("$.type").value(PROBLEM + "invalid-video-range"));

		long videoId = id(api.json(post(base + "/videos"), alex,
				"{\"url\":\"https://www.youtube.com/watch?v=abc\",\"title\":\"Demo\",\"startSeconds\":5}")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.provider").value("YOUTUBE")));
		api.perform(get(base), alex).andExpect(jsonPath("$.videos[0].title").value("Demo"));

		api.perform(delete(base + "/videos/" + videoId), alex).andExpect(status().isNoContent());
		api.perform(delete(base + "/videos/" + videoId), alex).andExpect(status().isNotFound());
	}

	@Test
	void deletedExercisesLeaveSearchButStayResolvable() throws Exception {
		TestUser alex = coach("Alex");
		long id = id(api.json(post("/api/v1/exercises"), alex, "{\"name\":\"Old drill\",\"category\":\"CORE\"}"));

		api.perform(get("/api/v1/exercises").param("q", "old drill"), alex).andExpect(jsonPath("$.total").value(1));
		api.perform(delete("/api/v1/exercises/" + id), alex).andExpect(status().isNoContent());
		api.perform(get("/api/v1/exercises").param("q", "old drill"), alex).andExpect(jsonPath("$.total").value(0));
		api.perform(get("/api/v1/exercises/" + id), alex).andExpect(status().isOk())
			.andExpect(jsonPath("$.deletedAt").exists());
		api.json(patch("/api/v1/exercises/" + id), alex, "{\"name\":\"Revived\"}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(PROBLEM + "exercise-deleted"));

		// Seeded exercises stay intact for other tests: deleting a global one needs an admin.
		api.perform(delete("/api/v1/exercises/" + exerciseId(alex, "plank")), alex).andExpect(status().isForbidden());
	}

	private TestUser coach(String name) throws Exception {
		TestUser user = api.verifiedUser(name);
		api.json(put("/api/v1/me/coach-profile"), user, "{\"specialities\":[]}").andExpect(status().isOk());
		return user;
	}

	private TestUser admin(String name) throws Exception {
		TestUser user = api.verifiedUser(name);
		assertThat(jdbc.update("update app_user set system_role = 'ADMIN' where id = ?", user.id())).isEqualTo(1);
		return user;
	}

	private long exerciseId(TestUser user, String slug) throws Exception {
		for (int page = 0; page < 10; page++) {
			List<Number> ids = JsonPath.read(
					body(api.perform(get("/api/v1/exercises?size=100&page=" + page), user)),
					"$.items[?(@.slug == '" + slug + "')].id");
			if (!ids.isEmpty()) {
				return ids.getFirst().longValue();
			}
		}
		throw new AssertionError("No exercise with slug " + slug);
	}

	private static long id(org.springframework.test.web.servlet.ResultActions result) throws Exception {
		return ((Number) JsonPath.read(body(result), "$.id")).longValue();
	}

}
