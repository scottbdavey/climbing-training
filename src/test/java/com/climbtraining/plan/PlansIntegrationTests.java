package com.climbtraining.plan;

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
import org.hamcrest.Matchers;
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
class PlansIntegrationTests {

	private static final String PROBLEM = "urn:climb-training:problem:";

	/** Test users live in Europe/London, so "today" for locking is London's date. */
	private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Europe/London"));

	private static final LocalDate NEXT_WEEK = TODAY.plusDays(7);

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
	void athleteBuildsAPlanStructure() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		long goalId = id(api.json(post("/api/v1/me/goals"), sam, "{\"title\":\"Climb V7\"}"));

		String plan = body(api.json(post("/api/v1/athletes/" + sam.id() + "/plans"), sam,
				"{\"name\":\"Font prep\",\"goalId\":" + goalId + "}")
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.plan.status").value("DRAFT"))
			.andExpect(jsonPath("$.plan.goal.name").value("Climb V7"))
			.andExpect(jsonPath("$.plan.createdBy.displayName").value("Sam"))
			.andExpect(jsonPath("$.canEditStructure").value(true))
			.andExpect(jsonPath("$.timezone").value("Europe/London")));
		long planId = ((Number) JsonPath.read(plan, "$.plan.id")).longValue();

		long base = phaseId(api.json(post("/api/v1/plans/" + planId + "/phases"), sam, """
				{"type":"BASE","name":"Base","focusAdaptations":[{"code":"ENDURANCE","priority":1}]}
				"""), "Base");
		long strength = phaseId(api.json(post("/api/v1/plans/" + planId + "/phases"), sam,
				"{\"type\":\"STRENGTH\",\"name\":\"Strength\"}"), "Strength");

		api.json(post("/api/v1/phases/" + base + "/weeks"), sam, week(NEXT_WEEK)).andExpect(status().isCreated());
		api.json(post("/api/v1/phases/" + strength + "/weeks"), sam, week(NEXT_WEEK.plusDays(7)))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.plan.startDate").value(NEXT_WEEK.toString()))
			.andExpect(jsonPath("$.plan.endDate").value(NEXT_WEEK.plusDays(13).toString()))
			.andExpect(jsonPath("$.phases[1].weeks[0].weekNumber").value(2));
		// Weeks can't overlap anywhere in the plan, even across phases.
		api.json(post("/api/v1/phases/" + strength + "/weeks"), sam, week(NEXT_WEEK.plusDays(3)))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "week-overlap"));

		api.json(post("/api/v1/phases/" + strength + "/reorder"), sam, "{\"position\":1}")
			.andExpect(jsonPath("$.phases[0].name").value("Strength"))
			.andExpect(jsonPath("$.phases[0].sequence").value(1))
			.andExpect(jsonPath("$.phases[1].name").value("Base"))
			.andExpect(jsonPath("$.phases[1].focusAdaptations[0].code").value("ENDURANCE"));

		api.json(patch("/api/v1/plans/" + planId), sam, "{\"goalId\":null,\"status\":\"ACTIVE\"}")
			.andExpect(jsonPath("$.plan.goal").doesNotExist())
			.andExpect(jsonPath("$.plan.status").value("ACTIVE"));
		api.perform(get("/api/v1/athletes/" + sam.id() + "/plans"), sam).andExpect(jsonPath("$.total").value(1));

		api.perform(delete("/api/v1/phases/" + base), sam).andExpect(status().isOk())
			.andExpect(jsonPath("$.phases.length()").value(1));
		api.perform(delete("/api/v1/plans/" + planId), sam).andExpect(status().isNoContent());
		api.perform(get("/api/v1/plans/" + planId), sam).andExpect(status().isNotFound());
	}

	@Test
	void coachesSeeTheSkeletonButOnlyTheCreatorEditsStructure() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		TestUser jo = api.verifiedUser("Jo");
		TestUser stranger = api.verifiedUser("Eve");
		api.link(alex, sam);
		long joRelationship = api.link(jo, sam);

		long planId = planFor(alex, sam, "Alex's plan");
		api.perform(get("/api/v1/plans/" + planId), sam).andExpect(jsonPath("$.canEditStructure").value(true));
		api.perform(get("/api/v1/plans/" + planId), jo).andExpect(status().isOk())
			.andExpect(jsonPath("$.canEditStructure").value(false));
		api.json(post("/api/v1/plans/" + planId + "/phases"), jo, "{\"type\":\"POWER\",\"name\":\"Mine\"}")
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.type").value(PROBLEM + "plan-structure-forbidden"));
		api.json(post("/api/v1/plans/" + planId + "/phases"), sam, "{\"type\":\"POWER\",\"name\":\"Power\"}")
			.andExpect(status().isCreated());

		api.perform(get("/api/v1/plans/" + planId), stranger).andExpect(status().isNotFound());
		api.json(post("/api/v1/athletes/" + sam.id() + "/plans"), stranger, "{\"name\":\"x\"}")
			.andExpect(status().isNotFound());

		api.perform(post("/api/v1/relationships/" + joRelationship + "/end"), sam).andExpect(status().isOk());
		api.perform(get("/api/v1/plans/" + planId), jo).andExpect(status().isNotFound());
	}

	@Test
	void otherCoachesSeeBusyBlocksAndOnlyAuthorsEditSessions() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		TestUser jo = api.verifiedUser("Jo");
		api.link(alex, sam);
		api.link(jo, sam);
		long planId = planFor(alex, sam, "Shared plan");
		long weekId = weekIn(alex, planId, NEXT_WEEK);

		long alexSession = id(api.json(post("/api/v1/weeks/" + weekId + "/sessions"), alex, """
				{"title":"Max hangs","sessionType":"HANGBOARD","dayOffset":1,"intensity":8,
				 "estimatedDurationMin":60,"coachNotes":"Half crimp only"}
				""").andExpect(status().isCreated())
			.andExpect(jsonPath("$.session.date").value(NEXT_WEEK.plusDays(1).toString()))
			.andExpect(jsonPath("$.scheduledStatus").value("SCHEDULED")), "$.session.id");
		// Jo adds to Alex's plan: any active coach can add sessions to existing weeks.
		long joSession = id(api.json(post("/api/v1/weeks/" + weekId + "/sessions"), jo,
				"{\"title\":\"Limit bouldering\",\"sessionType\":\"LIMIT_BOULDERING\",\"dayOffset\":3}")
			.andExpect(status().isCreated()), "$.session.id");

		api.perform(get("/api/v1/sessions/" + alexSession), jo).andExpect(status().isOk())
			.andExpect(jsonPath("$.session.detailLevel").value("BUSY_BLOCK"))
			.andExpect(jsonPath("$.session.sessionType").value("HANGBOARD"))
			.andExpect(jsonPath("$.session.intensity").value(8))
			.andExpect(jsonPath("$.session.estimatedDurationMin").value(60))
			.andExpect(jsonPath("$.session.title").doesNotExist())
			.andExpect(jsonPath("$.session.author").doesNotExist())
			.andExpect(jsonPath("$.coachNotes").doesNotExist())
			.andExpect(jsonPath("$.prescriptions").doesNotExist());
		api.perform(get("/api/v1/sessions/" + alexSession), sam)
			.andExpect(jsonPath("$.session.detailLevel").value("FULL"))
			.andExpect(jsonPath("$.coachNotes").value("Half crimp only"));
		api.perform(get("/api/v1/plans/" + planId), jo)
			.andExpect(jsonPath("$.phases[0].weeks[0].sessions[?(@.id == " + alexSession + ")].title").value(
					Matchers.contains((Object) null)))
			.andExpect(jsonPath("$.phases[0].weeks[0].sessions[?(@.id == " + joSession + ")].title")
				.value("Limit bouldering"));

		api.json(patch("/api/v1/sessions/" + alexSession), jo, "{\"title\":\"Hijacked\"}")
			.andExpect(status().isForbidden());
		api.json(patch("/api/v1/sessions/" + alexSession), sam, "{\"title\":\"Mine\"}")
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.type").value(PROBLEM + "not-session-author"));
		api.json(patch("/api/v1/sessions/" + alexSession), alex, "{\"intensity\":null,\"title\":\"Max hangs v2\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.session.intensity").doesNotExist())
			.andExpect(jsonPath("$.session.title").value("Max hangs v2"));

		// The athlete can cancel a coach's session; it stays as history.
		api.perform(delete("/api/v1/sessions/" + joSession), sam).andExpect(status().isNoContent());
		api.perform(get("/api/v1/sessions/" + joSession), sam)
			.andExpect(jsonPath("$.session.status").value("CANCELLED"))
			.andExpect(jsonPath("$.session.cancelReason").value("CANCELLED_BY_ATHLETE"))
			.andExpect(jsonPath("$.scheduledStatus").value("CANCELLED"));
		api.json(patch("/api/v1/sessions/" + joSession), jo, "{\"title\":\"Back\"}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(PROBLEM + "session-cancelled"));
	}

	@Test
	void pastSessionsAreLocked() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		long planId = planFor(sam, sam, "Mine");
		long pastWeek = weekIn(sam, planId, TODAY.minusDays(14));
		api.json(post("/api/v1/weeks/" + pastWeek + "/sessions"), sam,
				"{\"title\":\"Too late\",\"sessionType\":\"STRENGTH\",\"dayOffset\":0}")
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "date-in-past"));

		long weekId = weekIn(sam, planId, TODAY);
		long sessionId = id(api.json(post("/api/v1/weeks/" + weekId + "/sessions"), sam,
				"{\"title\":\"Pulls\",\"sessionType\":\"STRENGTH\",\"dayOffset\":0}"), "$.session.id");
		// Simulate time passing: the session is now yesterday.
		jdbc.update("update scheduled_session set scheduled_date = ? where planned_session_id = ?",
				TODAY.minusDays(1), sessionId);

		api.perform(get("/api/v1/sessions/" + sessionId), sam).andExpect(jsonPath("$.session.locked").value(true));
		api.json(patch("/api/v1/sessions/" + sessionId), sam, "{\"title\":\"Edited\"}")
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(PROBLEM + "session-locked"));
		api.perform(delete("/api/v1/sessions/" + sessionId), sam).andExpect(status().isConflict());
		api.perform(delete("/api/v1/weeks/" + weekId), sam).andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(PROBLEM + "contains-locked-sessions"));
		api.perform(delete("/api/v1/plans/" + planId), sam).andExpect(status().isConflict());
		// Renaming and annotating stays possible.
		api.json(patch("/api/v1/weeks/" + weekId), sam, "{\"intent\":\"test week\"}").andExpect(status().isOk());
	}

	@Test
	void prescriptionsWithSetsAndImplements() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		long planId = planFor(sam, sam, "Strength");
		long weekId = weekIn(sam, planId, NEXT_WEEK);
		long sessionId = id(api.json(post("/api/v1/weeks/" + weekId + "/sessions"), sam,
				"{\"title\":\"Pulls\",\"sessionType\":\"STRENGTH\",\"dayOffset\":2}"), "$.session.id");
		String sessions = "/api/v1/sessions/" + sessionId;
		long pullUps = exerciseId(sam, "pull-ups");
		long campus = exerciseId(sam, "campus-ladders");

		String created = body(api.json(post(sessions + "/prescriptions"), sam, """
				{"exerciseId":%d,"implement":"RINGS","sets":3,"restBetweenSetsSeconds":180,
				 "defaults":{"reps":5,"loadType":"ADDED_KG","loadValue":10,"tempo":"3-1-1-0"}}
				""".formatted(pullUps))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.prescriptions[0].implement").value("RINGS"))
			.andExpect(jsonPath("$.prescriptions[0].prescribedSets.length()").value(3))
			.andExpect(jsonPath("$.prescriptions[0].prescribedSets[2].dose.loadValue").value(10))
			.andExpect(jsonPath("$.prescriptions[0].prescribedSets[2].restAfterSeconds").value(180)));
		long prescriptionId = ((Number) JsonPath.read(created, "$.prescriptions[0].id")).longValue();

		// The implement must be one of the exercise's alternatives.
		api.json(patch("/api/v1/prescriptions/" + prescriptionId), sam, "{\"implement\":\"CAMPUS_BOARD\"}")
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "implement-not-allowed"));
		api.json(patch("/api/v1/prescriptions/" + prescriptionId), sam, "{\"implement\":null}")
			.andExpect(jsonPath("$.prescriptions[0].implement").doesNotExist());

		// A pyramid replaces the generated sets.
		api.json(put("/api/v1/prescriptions/" + prescriptionId + "/sets"), sam, """
				[{"dose":{"reps":5,"loadType":"ADDED_KG","loadValue":10}},
				 {"dose":{"reps":3,"loadType":"ADDED_KG","loadValue":15}},
				 {"dose":{"reps":1,"loadType":"ADDED_KG","loadValue":20},"restAfterSeconds":240}]
				""")
			.andExpect(jsonPath("$.prescriptions[0].sets").value(3))
			.andExpect(jsonPath("$.prescriptions[0].prescribedSets[1].dose.reps").value(3))
			.andExpect(jsonPath("$.prescriptions[0].prescribedSets[2].setNumber").value(3));
		api.json(put("/api/v1/prescriptions/" + prescriptionId + "/sets"), sam,
				"[{\"dose\":{\"loadType\":\"BODYWEIGHT\",\"loadValue\":5}}]")
			.andExpect(status().isBadRequest());
		api.json(put("/api/v1/prescriptions/" + prescriptionId + "/sets"), sam,
				"[{\"dose\":{\"loadType\":\"ADDED_KG\"}}]")
			.andExpect(status().isBadRequest());

		api.json(post(sessions + "/prescriptions"), sam, "{\"exerciseId\":" + campus + "}")
			.andExpect(jsonPath("$.prescriptions[1].sequence").value(2));
		api.perform(delete("/api/v1/prescriptions/" + prescriptionId), sam).andExpect(status().isOk())
			.andExpect(jsonPath("$.prescriptions.length()").value(1))
			.andExpect(jsonPath("$.prescriptions[0].sequence").value(1));
		api.json(post(sessions + "/prescriptions"), sam, "{\"exerciseId\":999999}")
			.andExpect(jsonPath("$.type").value(PROBLEM + "unknown-exercise"));
	}

	@Test
	void privateExercisesBecomeVisibleThroughPlansThatUseThem() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		TestUser jo = api.verifiedUser("Jo");
		TestUser stranger = api.verifiedUser("Eve");
		api.link(alex, sam);
		api.link(jo, sam);
		long exerciseId = id(api.json(post("/api/v1/exercises"), alex,
				"{\"name\":\"Alex's secret drill\",\"category\":\"FINGER\"}"), "$.id");
		api.perform(get("/api/v1/exercises/" + exerciseId), sam).andExpect(status().isNotFound());

		long planId = planFor(alex, sam, "Plan");
		long weekId = weekIn(alex, planId, NEXT_WEEK);
		long sessionId = id(api.json(post("/api/v1/weeks/" + weekId + "/sessions"), alex,
				"{\"title\":\"Fingers\",\"sessionType\":\"HANGBOARD\",\"dayOffset\":0}"), "$.session.id");
		api.json(post("/api/v1/sessions/" + sessionId + "/prescriptions"), alex, "{\"exerciseId\":" + exerciseId + "}")
			.andExpect(status().isCreated());

		api.perform(get("/api/v1/exercises/" + exerciseId), sam).andExpect(status().isOk());
		api.perform(get("/api/v1/exercises/" + exerciseId), jo).andExpect(status().isOk());
		api.perform(get("/api/v1/exercises/" + exerciseId), stranger).andExpect(status().isNotFound());
		// Visible, but still only the owner can change it.
		api.json(patch("/api/v1/exercises/" + exerciseId), jo, "{\"name\":\"Mine\"}")
			.andExpect(status().isForbidden());
	}

	@Test
	void endingARelationshipCancelsTheCoachsUpcomingSessions() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		long relationship = api.link(alex, sam);
		long planId = planFor(alex, sam, "Alex's plan");
		long weekId = weekIn(alex, planId, NEXT_WEEK);
		long coachSession = id(api.json(post("/api/v1/weeks/" + weekId + "/sessions"), alex,
				"{\"title\":\"Campus\",\"sessionType\":\"POWER\",\"dayOffset\":0}"), "$.session.id");
		long ownSession = id(api.json(post("/api/v1/weeks/" + weekId + "/sessions"), sam,
				"{\"title\":\"My ARC\",\"sessionType\":\"ENDURANCE_ARC\",\"dayOffset\":2}"), "$.session.id");

		api.perform(post("/api/v1/relationships/" + relationship + "/end"), alex).andExpect(status().isOk());

		api.perform(get("/api/v1/sessions/" + coachSession), sam)
			.andExpect(jsonPath("$.session.status").value("CANCELLED"))
			.andExpect(jsonPath("$.session.cancelReason").value("COACH_REMOVED"));
		api.perform(get("/api/v1/sessions/" + ownSession), sam).andExpect(jsonPath("$.session.status").value("ACTIVE"));
		// The plan stays with the athlete, still attributed to the coach.
		api.perform(get("/api/v1/plans/" + planId), sam).andExpect(jsonPath("$.plan.createdBy.displayName").value("Alex"));
	}

	private long planFor(TestUser creator, TestUser athlete, String name) throws Exception {
		return id(api.json(post("/api/v1/athletes/" + athlete.id() + "/plans"), creator, "{\"name\":\"" + name + "\"}")
			.andExpect(status().isCreated()), "$.plan.id");
	}

	/** Adds a phase and a week starting {@code start}; returns the week id. */
	private long weekIn(TestUser user, long planId, LocalDate start) throws Exception {
		String phase = body(api.json(post("/api/v1/plans/" + planId + "/phases"), user,
				"{\"type\":\"OTHER\",\"name\":\"Phase " + start + "\"}").andExpect(status().isCreated()));
		List<Number> phaseIds = JsonPath.read(phase, "$.phases[?(@.name == 'Phase " + start + "')].id");
		String plan = body(api.json(post("/api/v1/phases/" + phaseIds.getFirst() + "/weeks"), user, week(start))
			.andExpect(status().isCreated()));
		List<Number> weekIds = JsonPath.read(plan, "$.phases[*].weeks[?(@.startDate == '" + start + "')].id");
		return weekIds.getFirst().longValue();
	}

	private static long phaseId(ResultActions result, String name) throws Exception {
		List<Number> ids = JsonPath.read(body(result.andExpect(status().isCreated())),
				"$.phases[?(@.name == '" + name + "')].id");
		return ids.getFirst().longValue();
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

	private static String week(LocalDate start) {
		return "{\"startDate\":\"" + start + "\"}";
	}

	private static long id(ResultActions result) throws Exception {
		return id(result, "$.id");
	}

	private static long id(ResultActions result, String path) throws Exception {
		return ((Number) JsonPath.read(body(result), path)).longValue();
	}

}
