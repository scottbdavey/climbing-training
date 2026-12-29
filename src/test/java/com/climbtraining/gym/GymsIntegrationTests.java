package com.climbtraining.gym;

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
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Testcontainers(disabledWithoutDocker = true)
class GymsIntegrationTests {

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
	void anyoneEditsGymsAndEveryChangeIsAudited() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser kim = api.verifiedUser("Kim");
		String city = "Leeds-" + System.nanoTime();
		long castle = id(api.json(post("/api/v1/gyms"), sam,
				"{\"name\":\"The Castle Climbing Centre\",\"city\":\"" + city + "\",\"country\":\"UK\"}")
			.andExpect(status().isCreated()));

		// Search before create: a similar name in the same city is flagged unless forced.
		api.json(post("/api/v1/gyms"), kim, "{\"name\":\"Castle\",\"city\":\"" + city + "\",\"country\":\"UK\"}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(PROBLEM + "possible-duplicate"))
			.andExpect(jsonPath("$.candidates[0].id").value(castle));
		long duplicate = id(api.json(post("/api/v1/gyms").param("force", "true"), kim,
				"{\"name\":\"Castle\",\"city\":\"" + city + "\",\"country\":\"UK\"}")
			.andExpect(status().isCreated()));
		api.json(post("/api/v1/gyms"), kim, "{\"name\":\"Depot\",\"city\":\"" + city + "\",\"country\":\"UK\"}")
			.andExpect(status().isCreated());
		api.perform(get("/api/v1/gyms").param("q", city.toLowerCase()), kim).andExpect(jsonPath("$.total").value(3));

		api.json(post("/api/v1/gyms/" + castle + "/equipment"), kim,
				"{\"equipment\":\"HANGBOARD\",\"notes\":\"Beastmaker 2000\"}")
			.andExpect(jsonPath("$.equipment[0].code").value("HANGBOARD"));
		api.json(post("/api/v1/gyms/" + castle + "/equipment"), kim, "{\"equipment\":\"MOONBOARD\"}")
			.andExpect(jsonPath("$.equipment.length()").value(2));
		api.perform(delete("/api/v1/gyms/" + castle + "/equipment/MOONBOARD"), sam)
			.andExpect(jsonPath("$.equipment.length()").value(1));
		api.json(post("/api/v1/gyms/" + castle + "/equipment"), kim, "{\"equipment\":\"WARP_DRIVE\"}")
			.andExpect(status().isUnprocessableContent());
		api.json(put("/api/v1/gyms/" + castle + "/circuit-grades"), kim, """
				{"grades":[{"colour":"Green","minNormalized":0,"maxNormalized":2},
				           {"colour":"Black","minNormalized":6,"maxNormalized":8}]}""")
			.andExpect(jsonPath("$.circuitGrades[1].midpoint").value(7));
		api.json(put("/api/v1/gyms/" + castle + "/circuit-grades"), kim, """
				{"grades":[{"colour":"Red","minNormalized":5,"maxNormalized":3}]}""")
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "invalid-range"));
		api.json(patch("/api/v1/gyms/" + castle), kim, "{\"name\":\"Vandalised\"}")
			.andExpect(jsonPath("$.name").value("Vandalised"));

		String audit = body(api.perform(get("/api/v1/gyms/" + castle + "/audit"), sam)
			.andExpect(jsonPath("$[0].action").value("UPDATED"))
			.andExpect(jsonPath("$[0].actor.displayName").value("Kim"))
			.andExpect(jsonPath("$[0].before.name").value("The Castle Climbing Centre"))
			.andExpect(jsonPath("$.length()").value(6)));
		long vandalism = ((Number) JsonPath.read(audit, "$[0].id")).longValue();
		long creation = ((Number) JsonPath.read(audit, "$[5].id")).longValue();

		// Admins revert edits and merge duplicates; nobody else can.
		api.perform(post("/api/v1/admin/gyms/" + castle + "/audit/" + vandalism + "/revert"), sam)
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.type").value(PROBLEM + "admin-only"));
		TestUser admin = api.verifiedUser("Admin");
		jdbc.update("update app_user set system_role = 'ADMIN' where id = ?", admin.id());
		api.perform(post("/api/v1/admin/gyms/" + castle + "/audit/" + vandalism + "/revert"), admin)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.name").value("The Castle Climbing Centre"));
		api.perform(post("/api/v1/admin/gyms/" + castle + "/audit/" + creation + "/revert"), admin)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(PROBLEM + "not-revertible"));
		api.perform(get("/api/v1/gyms/" + castle + "/audit"), sam)
			.andExpect(jsonPath("$[0].action").value("REVERTED"))
			.andExpect(jsonPath("$[0].after.revertedEntryId").value(vandalism));

		// Merge: Kim climbs at the duplicate (primary) and logged a session there.
		api.json(post("/api/v1/me/gyms"), kim, "{\"gymId\":" + duplicate + ",\"primary\":true}").andExpect(status().isOk());
		api.json(post("/api/v1/gyms/" + duplicate + "/equipment"), kim, "{\"equipment\":\"CAMPUS_BOARD\"}");
		long session = id(api.json(post("/api/v1/athletes/" + kim.id() + "/actual-sessions"), kim, """
				{"startedAt":"%s","locationType":"GYM","gymId":%d}""".formatted(Instant.now().minus(1, ChronoUnit.HOURS),
				duplicate)), "$.session.id");
		api.perform(post("/api/v1/admin/gyms/" + duplicate + "/merge-into/" + castle), admin)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(castle))
			.andExpect(jsonPath("$.equipment[*].code").value(
					org.hamcrest.Matchers.containsInAnyOrder("HANGBOARD", "CAMPUS_BOARD")));
		api.perform(get("/api/v1/gyms/" + duplicate), sam)
			.andExpect(jsonPath("$.id").value(castle))
			.andExpect(jsonPath("$.requestedId").value(duplicate));
		api.perform(get("/api/v1/me/gyms"), kim)
			.andExpect(jsonPath("$[0].gym.id").value(castle))
			.andExpect(jsonPath("$[0].primary").value(true));
		api.perform(get("/api/v1/actual-sessions/" + session), kim).andExpect(jsonPath("$.gym.id").value(castle));
		api.perform(get("/api/v1/gyms").param("q", city.toLowerCase()), kim).andExpect(jsonPath("$.total").value(2));
	}

	@Test
	void usersListTheirGymsAndKitAndCoachesSeeThem() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		api.link(alex, sam);
		String city = "Sheffield-" + System.nanoTime();
		long foundry = id(api.json(post("/api/v1/gyms"), sam,
				"{\"name\":\"Foundry\",\"city\":\"" + city + "\",\"country\":\"UK\"}"));
		long works = id(api.json(post("/api/v1/gyms"), sam,
				"{\"name\":\"The Works\",\"city\":\"" + city + "\",\"country\":\"UK\"}"));

		api.json(post("/api/v1/me/gyms"), sam, "{\"gymId\":" + foundry + ",\"primary\":true}");
		api.json(post("/api/v1/me/gyms"), sam, "{\"gymId\":" + works + ",\"primary\":true}")
			.andExpect(jsonPath("$[0].gym.name").value("The Works"))
			.andExpect(jsonPath("$[0].primary").value(true))
			.andExpect(jsonPath("$[1].primary").value(false));
		api.json(post("/api/v1/me/equipment"), sam, "{\"equipment\":\"HANGBOARD\",\"location\":\"HOME\"}")
			.andExpect(status().isCreated());
		api.json(post("/api/v1/me/equipment"), sam, "{\"equipment\":\"HANGBOARD\",\"location\":\"HOME\"}")
			.andExpect(status().isConflict());
		String kit = body(api.json(post("/api/v1/me/equipment"), sam,
				"{\"equipment\":\"LIFTING_EDGE\",\"location\":\"PORTABLE\",\"notes\":\"Tindeq\"}"));

		api.perform(get("/api/v1/clients/" + sam.id()), alex)
			.andExpect(jsonPath("$.equipment.length()").value(2))
			.andExpect(jsonPath("$.gyms[0].gym.name").value("The Works"));

		long edge = ((Number) JsonPath.read(kit, "$[1].id")).longValue();
		api.perform(delete("/api/v1/me/equipment/" + edge), alex).andExpect(status().isNotFound());
		api.perform(delete("/api/v1/me/equipment/" + edge), sam).andExpect(status().isNoContent());
		api.perform(delete("/api/v1/me/gyms/" + works), sam).andExpect(status().isNoContent());
		api.perform(get("/api/v1/me/gyms"), sam).andExpect(jsonPath("$.length()").value(1));
		api.perform(get("/api/v1/me/equipment"), sam).andExpect(jsonPath("$.length()").value(1));
	}

	private static long id(ResultActions result) throws Exception {
		return id(result, "$.id");
	}

	private static long id(ResultActions result, String path) throws Exception {
		return ((Number) JsonPath.read(body(result), path)).longValue();
	}

}
