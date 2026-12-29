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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Testcontainers(disabledWithoutDocker = true)
class ActualsIntegrationTests {

	private static final String PROBLEM = "urn:climb-training:problem:";

	private static final ZoneId LONDON = ZoneId.of("Europe/London");

	/** Test users live in Europe/London, so "today" is London's date. */
	private static final LocalDate TODAY = LocalDate.now(LONDON);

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
	void loggingAndLinkingDrivesComplianceAndLocking() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		api.link(alex, sam);
		long weekId = weekIn(alex, planFor(alex, sam), TODAY.minusDays(1));
		long sessionId = sessionIn(alex, weekId, "Max hangs", "HANGBOARD", 1);
		String withPrescription = prescribe(alex, sessionId, exerciseId(alex, "max-hangs"), 3);
		long prescriptionId = id(withPrescription, "$.prescriptions[0].id");
		List<Number> setIds = JsonPath.read(withPrescription, "$.prescriptions[0].prescribedSets[*].id");
		long scheduledId = scheduledIdOf(sam, sessionId);
		long actualId = logSession(sam, Instant.now().minus(1, ChronoUnit.MINUTES));

		api.perform(get("/api/v1/actual-sessions/" + actualId + "/suggested-links"), sam)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$[0].scheduledSessionId").value(scheduledId))
			.andExpect(jsonPath("$[0].sameDay").value(true))
			.andExpect(jsonPath("$[0].exerciseMatch").value(0.0));

		// Linked but nothing logged yet: PARTIAL, and the session is now locked against edits.
		link(sam, actualId, scheduledId).andExpect(status().isCreated())
			.andExpect(jsonPath("$.links[0].status").value("PARTIAL"));
		api.json(patch("/api/v1/sessions/" + sessionId), alex, "{\"title\":\"Edited\"}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(PROBLEM + "session-locked"));
		api.perform(get("/api/v1/actual-sessions/" + actualId + "/suggested-links"), sam)
			.andExpect(jsonPath("$.length()").value(0));

		// Two of three prescribed sets plus an extra one.
		String logged = body(api.json(post("/api/v1/actual-sessions/" + actualId + "/exercises"), sam, """
				{"exerciseId":%d,"prescriptionId":%d,"sets":[
				  {"performance":{"reps":1,"loadType":"ADDED_KG","loadValue":10,"durationSeconds":10},"prescriptionSetId":%d},
				  {"performance":{"reps":1,"loadType":"ADDED_KG","loadValue":12.5,"durationSeconds":10},"prescriptionSetId":%d},
				  {"performance":{"reps":1,"loadType":"BODYWEIGHT","durationSeconds":7},"completed":false,"failureNote":"Pumped"}]}
				""".formatted(exerciseId(sam, "max-hangs"), prescriptionId, setIds.get(0).longValue(),
				setIds.get(1).longValue()))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.exercises[0].substitutedFor").doesNotExist())
			.andExpect(jsonPath("$.exercises[0].scheduledSessionId").value(scheduledId))
			.andExpect(jsonPath("$.exercises[0].sets[2].prescriptionSetId").doesNotExist())
			.andExpect(jsonPath("$.links[0].status").value("PARTIAL")));
		long actualExerciseId = id(logged, "$.exercises[0].id");

		api.perform(get("/api/v1/scheduled-sessions/" + scheduledId + "/compliance"), alex)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.actualSessionId").value(actualId))
			.andExpect(jsonPath("$.status").value("PARTIAL"))
			.andExpect(jsonPath("$.prescribedSets").value(3))
			.andExpect(jsonPath("$.loggedSets").value(2))
			.andExpect(jsonPath("$.missingSets").value(1))
			.andExpect(jsonPath("$.extraSets").value(1))
			.andExpect(jsonPath("$.prescriptions[0].sets[1].actual.performance.loadValue").value(12.5))
			.andExpect(jsonPath("$.prescriptions[0].sets[2].actual").doesNotExist())
			.andExpect(jsonPath("$.prescriptions[0].extraSets[0].failureNote").value("Pumped"));

		// Every prescribed set logged: COMPLETED.
		String allSets = setIds.stream()
			.map(setId -> "{\"performance\":{\"reps\":1,\"loadType\":\"ADDED_KG\",\"loadValue\":10},"
					+ "\"prescriptionSetId\":" + setId + "}")
			.reduce((a, b) -> a + "," + b)
			.orElseThrow();
		api.json(put("/api/v1/actual-exercises/" + actualExerciseId + "/sets"), sam, "[" + allSets + "]")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.links[0].status").value("COMPLETED"));
		api.perform(get("/api/v1/athletes/" + sam.id() + "/schedule").param("from", TODAY.toString())
			.param("to", TODAY.toString()), sam)
			.andExpect(jsonPath("$.sessions[0].status").value("COMPLETED"))
			.andExpect(jsonPath("$.sessions[0].locked").value(true))
			.andExpect(jsonPath("$.sessions[0].weekStart").value(TODAY.minusDays(1).toString()));
		api.perform(post("/api/v1/scheduled-sessions/" + scheduledId + "/skip"), sam)
			.andExpect(status().isConflict());

		// Unlinking keeps the logged values but drops the prescription link, and unlocks the session.
		api.perform(delete("/api/v1/actual-sessions/" + actualId + "/links/" + scheduledId), sam)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.links.length()").value(0))
			.andExpect(jsonPath("$.exercises[0].prescriptionId").doesNotExist())
			.andExpect(jsonPath("$.exercises[0].sets.length()").value(3))
			.andExpect(jsonPath("$.exercises[0].sets[0].prescriptionSetId").doesNotExist());
		api.perform(get("/api/v1/sessions/" + sessionId), alex)
			.andExpect(jsonPath("$.scheduledStatus").value("SCHEDULED"))
			.andExpect(jsonPath("$.session.locked").value(false));

		// Deleting the actual after relinking frees the session again.
		link(sam, actualId, scheduledId).andExpect(status().isCreated());
		api.perform(delete("/api/v1/actual-sessions/" + actualId), sam).andExpect(status().isNoContent());
		api.perform(get("/api/v1/sessions/" + sessionId), alex)
			.andExpect(jsonPath("$.scheduledStatus").value("SCHEDULED"));
	}

	@Test
	void doingADifferentExerciseIsASubstitution() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		api.link(alex, sam);
		long sessionId = sessionIn(alex, weekIn(alex, planFor(alex, sam), TODAY), "Fingers", "HANGBOARD", 0);
		String plan = prescribe(alex, sessionId, exerciseId(alex, "max-hangs"), 1);
		long prescriptionId = id(plan, "$.prescriptions[0].id");
		long setId = id(plan, "$.prescriptions[0].prescribedSets[0].id");
		long scheduledId = scheduledIdOf(sam, sessionId);
		long actualId = logSession(sam, Instant.now().minus(30, ChronoUnit.MINUTES));
		link(sam, actualId, scheduledId).andExpect(status().isCreated());

		api.json(post("/api/v1/actual-sessions/" + actualId + "/exercises"), sam, """
				{"exerciseId":%d,"prescriptionId":%d,"sets":[{"performance":{"reps":5},"prescriptionSetId":%d}]}
				""".formatted(exerciseId(sam, "min-edge-hangs"), prescriptionId, setId))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.exercises[0].exercise.slug").value("min-edge-hangs"))
			.andExpect(jsonPath("$.exercises[0].substitutedFor.slug").value("max-hangs"))
			.andExpect(jsonPath("$.links[0].status").value("COMPLETED"));
		api.perform(get("/api/v1/scheduled-sessions/" + scheduledId + "/compliance"), sam)
			.andExpect(jsonPath("$.prescriptions[0].exercise.slug").value("max-hangs"))
			.andExpect(jsonPath("$.prescriptions[0].substitutedWith[0].slug").value("min-edge-hangs"))
			.andExpect(jsonPath("$.missingSets").value(0));
	}

	@Test
	void coachesSeeOnlyWhatIsLinkedToTheirSessions() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		TestUser jo = api.verifiedUser("Jo");
		TestUser stranger = api.verifiedUser("Eve");
		api.link(alex, sam);
		api.link(jo, sam);
		long alexSession = sessionIn(alex, weekIn(alex, planFor(alex, sam), TODAY), "Hangs", "HANGBOARD", 0);
		long joSession = sessionIn(jo, weekIn(jo, planFor(jo, sam), TODAY), "Limit", "LIMIT_BOULDERING", 0);
		long alexPrescription = id(prescribe(alex, alexSession, exerciseId(alex, "max-hangs"), 1),
				"$.prescriptions[0].id");
		long joPrescription = id(prescribe(jo, joSession, exerciseId(jo, "min-edge-hangs"), 1),
				"$.prescriptions[0].id");

		// One gym session covering both coaches' work.
		long actualId = logSession(sam, Instant.now().minus(2, ChronoUnit.HOURS));
		link(sam, actualId, scheduledIdOf(sam, alexSession)).andExpect(status().isCreated());
		link(sam, actualId, scheduledIdOf(sam, joSession)).andExpect(status().isCreated());
		addExercise(sam, actualId, exerciseId(sam, "max-hangs"), alexPrescription);
		addExercise(sam, actualId, exerciseId(sam, "min-edge-hangs"), joPrescription);
		addExercise(sam, actualId, exerciseId(sam, "max-hangs"), null);

		api.perform(get("/api/v1/actual-sessions/" + actualId), sam)
			.andExpect(jsonPath("$.session.detailLevel").value("FULL"))
			.andExpect(jsonPath("$.notes").value("Felt strong"))
			.andExpect(jsonPath("$.links.length()").value(2))
			.andExpect(jsonPath("$.exercises.length()").value(3));
		api.perform(get("/api/v1/actual-sessions/" + actualId), alex)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.session.detailLevel").value("LINKED"))
			.andExpect(jsonPath("$.session.sessionRpe").value(7))
			.andExpect(jsonPath("$.notes").doesNotExist())
			.andExpect(jsonPath("$.links.length()").value(1))
			.andExpect(jsonPath("$.links[0].title").value("Hangs"))
			.andExpect(jsonPath("$.exercises.length()").value(1))
			.andExpect(jsonPath("$.exercises[0].prescriptionId").value(alexPrescription));
		api.perform(get("/api/v1/scheduled-sessions/" + scheduledIdOf(sam, joSession) + "/compliance"), alex)
			.andExpect(status().isNotFound());

		// An actual linked to none of Alex's sessions is a busy block to him.
		long unlinked = logSession(sam, Instant.now().minus(1, ChronoUnit.DAYS));
		api.perform(get("/api/v1/actual-sessions/" + unlinked), alex)
			.andExpect(jsonPath("$.session.detailLevel").value("BUSY_BLOCK"))
			.andExpect(jsonPath("$.session.durationMinutes").value(60))
			.andExpect(jsonPath("$.session.locationType").value("GYM"))
			.andExpect(jsonPath("$.locationText").doesNotExist())
			.andExpect(jsonPath("$.exercises.length()").value(0));
		api.perform(get("/api/v1/athletes/" + sam.id() + "/actual-sessions"), alex)
			.andExpect(jsonPath("$.total").value(2))
			.andExpect(jsonPath("$.items[0].detailLevel").value("LINKED"))
			.andExpect(jsonPath("$.items[1].detailLevel").value("BUSY_BLOCK"));

		api.json(post("/api/v1/actual-sessions/" + actualId + "/exercises"), alex,
				"{\"exerciseId\":" + exerciseId(alex, "max-hangs") + "}")
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.type").value(PROBLEM + "actuals-athlete-only"));
		api.json(post("/api/v1/athletes/" + sam.id() + "/actual-sessions"), alex, actualBody(Instant.now()))
			.andExpect(status().isForbidden());
		api.perform(get("/api/v1/actual-sessions/" + actualId), stranger).andExpect(status().isNotFound());
		api.perform(get("/api/v1/athletes/" + sam.id() + "/actual-sessions"), stranger)
			.andExpect(status().isNotFound());
	}

	@Test
	void loggingRulesAreEnforced() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser kim = api.verifiedUser("Kim");
		TestUser alex = api.verifiedUser("Alex");
		api.link(alex, sam);
		long planId = planFor(alex, sam);
		long sessionId = sessionIn(alex, weekIn(alex, planId, TODAY), "Hangs", "HANGBOARD", 0);
		long otherSession = sessionIn(alex, weekIn(alex, planId, TODAY.plusDays(7)), "Later", "HANGBOARD", 0);
		String plan = prescribe(alex, sessionId, exerciseId(alex, "max-hangs"), 1);
		long otherPrescription = id(prescribe(alex, otherSession, exerciseId(alex, "max-hangs"), 1),
				"$.prescriptions[0].id");
		long scheduledId = scheduledIdOf(sam, sessionId);
		String sessions = "/api/v1/athletes/" + sam.id() + "/actual-sessions";

		api.json(post(sessions), sam, actualBody(Instant.now().plus(1, ChronoUnit.HOURS)))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "started-in-future"));
		api.json(post(sessions), sam, """
				{"startedAt":"2026-01-10T10:00:00Z","endedAt":"2026-01-10T09:00:00Z","locationType":"HOME"}
				""").andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "invalid-times"));
		// The local date is the day the session started in its timezone.
		api.json(post(sessions), sam, "{\"startedAt\":\"2026-01-10T23:30:00Z\",\"locationType\":\"HOME\"}")
			.andExpect(jsonPath("$.session.localDate").value("2026-01-10"));
		api.json(post(sessions), sam, """
				{"startedAt":"2026-01-10T23:30:00Z","timezone":"Australia/Sydney","locationType":"HOME"}
				""").andExpect(jsonPath("$.session.localDate").value("2026-01-11"));

		long actualId = logSession(sam, Instant.now().minus(1, ChronoUnit.HOURS));
		api.json(post("/api/v1/actual-sessions/" + actualId + "/exercises"), sam,
				"{\"exerciseId\":" + exerciseId(sam, "max-hangs") + ",\"prescriptionId\":" + otherPrescription + "}")
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "prescription-not-linked"));

		link(sam, actualId, scheduledId).andExpect(status().isCreated());
		long prescriptionId = id(plan, "$.prescriptions[0].id");
		long setId = id(plan, "$.prescriptions[0].prescribedSets[0].id");
		api.json(post("/api/v1/actual-sessions/" + actualId + "/exercises"), sam, """
				{"exerciseId":%d,"sets":[{"performance":{"reps":1},"prescriptionSetId":%d}]}
				""".formatted(exerciseId(sam, "max-hangs"), setId))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "prescription-set-not-linked"));
		api.json(post("/api/v1/actual-sessions/" + actualId + "/exercises"), sam, """
				{"exerciseId":%d,"prescriptionId":%d,"sets":[
				  {"performance":{"reps":1},"prescriptionSetId":%d},{"performance":{"reps":1},"prescriptionSetId":%d}]}
				""".formatted(exerciseId(sam, "max-hangs"), prescriptionId, setId, setId))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "duplicate-prescription-set"));
		api.json(post("/api/v1/actual-sessions/" + actualId + "/exercises"), sam, """
				{"exerciseId":%d,"implement":"BARBELL"}""".formatted(exerciseId(sam, "max-hangs")))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "implement-not-allowed"));
		api.json(post("/api/v1/actual-sessions/" + actualId + "/exercises"), sam, """
				{"exerciseId":%d,"sets":[{"performance":{"loadType":"ADDED_KG"}}]}
				""".formatted(exerciseId(sam, "max-hangs")))
			.andExpect(status().isBadRequest());

		// A scheduled session links to at most one actual, and only the athlete's own.
		long second = logSession(sam, Instant.now().minus(30, ChronoUnit.MINUTES));
		link(sam, second, scheduledId).andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(PROBLEM + "already-linked"));
		long kimActual = logSession(kim, Instant.now().minus(30, ChronoUnit.MINUTES));
		link(kim, kimActual, scheduledId).andExpect(status().isNotFound());
		api.perform(delete("/api/v1/actual-sessions/" + actualId + "/links/" + scheduledIdOf(sam, otherSession)), sam)
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.type").value(PROBLEM + "link-not-found"));
		api.perform(get("/api/v1/actual-sessions/" + actualId), kim).andExpect(status().isNotFound());
	}

	// Helpers ---------------------------------------------------------------------------------------------

	private long logSession(TestUser athlete, Instant startedAt) throws Exception {
		return id(body(api.json(post("/api/v1/athletes/" + athlete.id() + "/actual-sessions"), athlete,
				actualBody(startedAt))
			.andExpect(status().isCreated())), "$.session.id");
	}

	private static String actualBody(Instant startedAt) {
		return """
				{"startedAt":"%s","endedAt":"%s","locationType":"GYM","locationText":"The Castle",
				 "sessionRpe":7,"felt":4,"notes":"Felt strong"}
				""".formatted(startedAt, startedAt.plus(1, ChronoUnit.HOURS));
	}

	private ResultActions link(TestUser athlete, long actualId, long scheduledId) throws Exception {
		return api.json(post("/api/v1/actual-sessions/" + actualId + "/links"), athlete,
				"{\"scheduledSessionId\":" + scheduledId + "}");
	}

	private void addExercise(TestUser athlete, long actualId, long exerciseId, Long prescriptionId) throws Exception {
		api.json(post("/api/v1/actual-sessions/" + actualId + "/exercises"), athlete,
				"{\"exerciseId\":" + exerciseId + ",\"prescriptionId\":" + prescriptionId + "}")
			.andExpect(status().isCreated());
	}

	private long planFor(TestUser creator, TestUser athlete) throws Exception {
		return id(body(api.json(post("/api/v1/athletes/" + athlete.id() + "/plans"), creator, "{\"name\":\"Plan\"}")
			.andExpect(status().isCreated())), "$.plan.id");
	}

	/** Adds a phase and a week starting {@code start}; returns the week id. */
	private long weekIn(TestUser user, long planId, LocalDate start) throws Exception {
		String phase = body(api.json(post("/api/v1/plans/" + planId + "/phases"), user,
				"{\"type\":\"OTHER\",\"name\":\"Phase " + start + "\"}").andExpect(status().isCreated()));
		List<Number> phaseIds = JsonPath.read(phase, "$.phases[?(@.name == 'Phase " + start + "')].id");
		String plan = body(api.json(post("/api/v1/phases/" + phaseIds.getFirst() + "/weeks"), user,
				"{\"startDate\":\"" + start + "\"}")
			.andExpect(status().isCreated()));
		List<Number> weekIds = JsonPath.read(plan, "$.phases[*].weeks[?(@.startDate == '" + start + "')].id");
		return weekIds.getFirst().longValue();
	}

	private long sessionIn(TestUser author, long weekId, String title, String type, int dayOffset) throws Exception {
		return id(body(api.json(post("/api/v1/weeks/" + weekId + "/sessions"), author,
				"{\"title\":\"%s\",\"sessionType\":\"%s\",\"dayOffset\":%d}".formatted(title, type, dayOffset))
			.andExpect(status().isCreated())), "$.session.id");
	}

	/** Prescribes {@code sets} sets of the exercise; returns the session detail. */
	private String prescribe(TestUser author, long sessionId, long exerciseId, int sets) throws Exception {
		return body(api.json(post("/api/v1/sessions/" + sessionId + "/prescriptions"), author, """
				{"exerciseId":%d,"sets":%d,"defaults":{"reps":1,"loadType":"ADDED_KG","loadValue":10,"durationSeconds":10}}
				""".formatted(exerciseId, sets)).andExpect(status().isCreated()));
	}

	private long scheduledIdOf(TestUser viewer, long sessionId) throws Exception {
		return id(body(api.perform(get("/api/v1/sessions/" + sessionId), viewer)), "$.session.scheduledSessionId");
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

	private static long id(String json, String path) {
		return ((Number) JsonPath.read(json, path)).longValue();
	}

}
