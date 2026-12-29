package com.climbtraining.plan;

import static com.climbtraining.support.ApiTestClient.body;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@Testcontainers(disabledWithoutDocker = true)
class ScheduleIntegrationTests {

	private static final String PROBLEM = "urn:climb-training:problem:";

	/** Test users live in Europe/London, so "today" is London's date. */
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
	void scheduleMergesPlansAndShowsOtherCoachesSessionsAsBusyBlocks() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		TestUser jo = api.verifiedUser("Jo");
		TestUser stranger = api.verifiedUser("Eve");
		api.link(alex, sam);
		long joRelationship = api.link(jo, sam);
		long alexWeek = weekIn(alex, planFor(alex, sam, "Fingers"), NEXT_WEEK);
		long joWeek = weekIn(jo, planFor(jo, sam, "Bouldering"), NEXT_WEEK);

		long hangs = sessionIn(alex, alexWeek, "Max hangs", "HANGBOARD", 1);
		long limit = sessionIn(jo, joWeek, "Limit bouldering", "LIMIT_BOULDERING", 1);
		long cancelled = sessionIn(jo, joWeek, "Cancelled", "POWER", 2);
		sessionIn(jo, joWeek, "Out of range", "POWER", 6);
		api.perform(delete("/api/v1/sessions/" + cancelled), jo).andExpect(status().isNoContent());

		String range = "/api/v1/athletes/" + sam.id() + "/schedule";
		api.perform(calendar(range, NEXT_WEEK, NEXT_WEEK.plusDays(5)), jo)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.timezone").value("Europe/London"))
			.andExpect(jsonPath("$.sessions.length()").value(2))
			.andExpect(jsonPath("$.sessions[0].sessionId").value(hangs))
			.andExpect(jsonPath("$.sessions[0].detailLevel").value("BUSY_BLOCK"))
			.andExpect(jsonPath("$.sessions[0].sessionType").value("HANGBOARD"))
			.andExpect(jsonPath("$.sessions[0].status").value("SCHEDULED"))
			.andExpect(jsonPath("$.sessions[0].title").doesNotExist())
			.andExpect(jsonPath("$.sessions[0].author").doesNotExist())
			.andExpect(jsonPath("$.sessions[1].sessionId").value(limit))
			.andExpect(jsonPath("$.sessions[1].detailLevel").value("FULL"))
			.andExpect(jsonPath("$.sessions[1].title").value("Limit bouldering"));
		api.perform(calendar(range, NEXT_WEEK, NEXT_WEEK.plusDays(5)), sam)
			.andExpect(jsonPath("$.sessions[0].title").value("Max hangs"))
			.andExpect(jsonPath("$.sessions[0].author.displayName").value("Alex"));

		api.perform(calendar(range, NEXT_WEEK, NEXT_WEEK.minusDays(1)), sam)
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "invalid-range"));
		api.perform(calendar(range, NEXT_WEEK, NEXT_WEEK.plusDays(366)), sam)
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "range-too-long"));
		api.perform(get(range).param("from", NEXT_WEEK.toString()), sam).andExpect(status().isBadRequest());

		api.perform(calendar(range, NEXT_WEEK, NEXT_WEEK), stranger).andExpect(status().isNotFound());
		api.perform(post("/api/v1/relationships/" + joRelationship + "/end"), sam).andExpect(status().isOk());
		api.perform(calendar(range, NEXT_WEEK, NEXT_WEEK), jo).andExpect(status().isNotFound());
	}

	@Test
	void athleteMovesSessionsWithinTheirWeekOnly() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		TestUser jo = api.verifiedUser("Jo");
		TestUser stranger = api.verifiedUser("Eve");
		api.link(alex, sam);
		api.link(jo, sam);
		long planId = planFor(alex, sam, "Fingers");
		long weekId = weekIn(alex, planId, TODAY.minusDays(3));
		weekIn(alex, planId, TODAY.plusDays(4));
		long sessionId = sessionIn(alex, weekId, "Max hangs", "HANGBOARD", 4);
		long scheduledId = scheduledIdOf(sam, sessionId);

		api.json(post("/api/v1/scheduled-sessions/" + scheduledId + "/move"), sam,
				"{\"date\":\"" + TODAY.plusDays(2) + "\",\"time\":\"18:30\"}")
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.date").value(TODAY.plusDays(2).toString()))
			.andExpect(jsonPath("$.scheduledTime").value("18:30:00"))
			.andExpect(jsonPath("$.originalDate").value(TODAY.plusDays(1).toString()))
			.andExpect(jsonPath("$.movedBy.displayName").value("Sam"))
			.andExpect(jsonPath("$.movedAt").exists());
		// The athlete moves the calendar entry; the plan's day offset is the coach's and stays put.
		api.perform(get("/api/v1/sessions/" + sessionId), alex)
			.andExpect(jsonPath("$.session.date").value(TODAY.plusDays(2).toString()))
			.andExpect(jsonPath("$.session.dayOffset").value(4))
			.andExpect(jsonPath("$.weekId").value(weekId));

		api.json(post("/api/v1/scheduled-sessions/" + scheduledId + "/move"), sam, move(TODAY.plusDays(4)))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "reschedule-outside-week"));
		api.json(post("/api/v1/scheduled-sessions/" + scheduledId + "/move"), sam, move(TODAY.minusDays(1)))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "date-in-past"));
		api.json(post("/api/v1/scheduled-sessions/" + scheduledId + "/move"), jo, move(TODAY))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.type").value(PROBLEM + "not-session-author"));
		api.json(post("/api/v1/scheduled-sessions/" + scheduledId + "/move"), stranger, move(TODAY))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.type").value(PROBLEM + "scheduled-session-not-found"));
		api.json(post("/api/v1/scheduled-sessions/" + scheduledId + "/move"), sam, "{}")
			.andExpect(status().isBadRequest());

		// Time passes: the session is now in the past and locked.
		jdbc.update("update scheduled_session set scheduled_date = ? where id = ?", TODAY.minusDays(1), scheduledId);
		api.json(post("/api/v1/scheduled-sessions/" + scheduledId + "/move"), sam, move(TODAY))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(PROBLEM + "session-locked"));
	}

	@Test
	void authorMovesTheirSessionAcrossTheWeeksOfThePlan() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		api.link(alex, sam);
		long planId = planFor(alex, sam, "Fingers");
		long firstWeek = weekIn(alex, planId, NEXT_WEEK);
		long secondWeek = weekIn(alex, planId, NEXT_WEEK.plusDays(7));
		long sessionId = sessionIn(alex, firstWeek, "Max hangs", "HANGBOARD", 1);
		long scheduledId = scheduledIdOf(alex, sessionId);

		api.json(post("/api/v1/scheduled-sessions/" + scheduledId + "/move"), alex, move(NEXT_WEEK.plusDays(9)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.date").value(NEXT_WEEK.plusDays(9).toString()))
			.andExpect(jsonPath("$.originalDate").value(NEXT_WEEK.plusDays(1).toString()));
		api.perform(get("/api/v1/sessions/" + sessionId), alex)
			.andExpect(jsonPath("$.weekId").value(secondWeek))
			.andExpect(jsonPath("$.session.dayOffset").value(2));
		api.perform(get("/api/v1/plans/" + planId), sam)
			.andExpect(jsonPath("$.phases[0].weeks[0].sessions.length()").value(0))
			.andExpect(jsonPath("$.phases[1].weeks[0].sessions[0].id").value(sessionId));

		api.json(post("/api/v1/scheduled-sessions/" + scheduledId + "/move"), alex, move(NEXT_WEEK.plusDays(14)))
			.andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.type").value(PROBLEM + "date-outside-plan"));
	}

	@Test
	void onlyTheAthleteSkipsAndSkippedSessionsStayPut() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		api.link(alex, sam);
		long weekId = weekIn(alex, planFor(alex, sam, "Fingers"), TODAY);
		long sessionId = sessionIn(alex, weekId, "Max hangs", "HANGBOARD", 2);
		long scheduledId = scheduledIdOf(sam, sessionId);

		api.perform(post("/api/v1/scheduled-sessions/" + scheduledId + "/skip"), alex)
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.type").value(PROBLEM + "skip-forbidden"));
		api.perform(post("/api/v1/scheduled-sessions/" + scheduledId + "/skip"), sam)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("SKIPPED"));
		api.perform(post("/api/v1/scheduled-sessions/" + scheduledId + "/skip"), sam)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("SKIPPED"));
		api.json(post("/api/v1/scheduled-sessions/" + scheduledId + "/move"), alex, move(TODAY.plusDays(3)))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(PROBLEM + "session-not-scheduled"));
		api.perform(get("/api/v1/sessions/" + sessionId), alex)
			.andExpect(jsonPath("$.scheduledStatus").value("SKIPPED"));

		// A missed session in the past can still be marked skipped, even though it is locked.
		long pastId = scheduledIdOf(sam, sessionIn(alex, weekId, "Pulls", "STRENGTH", 3));
		jdbc.update("update scheduled_session set scheduled_date = ? where id = ?", TODAY.minusDays(1), pastId);
		api.perform(post("/api/v1/scheduled-sessions/" + pastId + "/skip"), sam)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.locked").value(true))
			.andExpect(jsonPath("$.status").value("SKIPPED"));

		long cancelledSession = sessionIn(alex, weekId, "Cancelled", "POWER", 4);
		api.perform(delete("/api/v1/sessions/" + cancelledSession), alex).andExpect(status().isNoContent());
		api.perform(post("/api/v1/scheduled-sessions/" + scheduledIdOf(sam, cancelledSession) + "/skip"), sam)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.type").value(PROBLEM + "session-cancelled"));
	}

	private static MockHttpServletRequestBuilder calendar(String path, LocalDate from, LocalDate to) {
		return get(path).param("from", from.toString()).param("to", to.toString());
	}

	private static String move(LocalDate date) {
		return "{\"date\":\"" + date + "\"}";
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
		String plan = body(api.json(post("/api/v1/phases/" + phaseIds.getFirst() + "/weeks"), user,
				"{\"startDate\":\"" + start + "\"}")
			.andExpect(status().isCreated()));
		List<Number> weekIds = JsonPath.read(plan, "$.phases[*].weeks[?(@.startDate == '" + start + "')].id");
		return weekIds.getFirst().longValue();
	}

	private long sessionIn(TestUser author, long weekId, String title, String type, int dayOffset) throws Exception {
		return id(api.json(post("/api/v1/weeks/" + weekId + "/sessions"), author,
				"{\"title\":\"%s\",\"sessionType\":\"%s\",\"dayOffset\":%d}".formatted(title, type, dayOffset))
			.andExpect(status().isCreated()), "$.session.id");
	}

	private long scheduledIdOf(TestUser viewer, long sessionId) throws Exception {
		return id(api.perform(get("/api/v1/sessions/" + sessionId), viewer), "$.session.scheduledSessionId");
	}

	private static long id(ResultActions result, String path) throws Exception {
		return ((Number) JsonPath.read(body(result), path)).longValue();
	}

}
