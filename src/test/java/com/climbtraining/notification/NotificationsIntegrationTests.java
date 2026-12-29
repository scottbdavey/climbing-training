package com.climbtraining.notification;

import static com.climbtraining.support.ApiTestClient.body;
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
class NotificationsIntegrationTests {

	private static final String FEED = "/api/v1/me/notifications";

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
	void invitesNotifyTheOtherParty() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		TestUser kim = api.verifiedUser("Kim");
		api.link(alex, sam);
		api.perform(get(FEED), sam)
			.andExpect(jsonPath("$.items[0].type").value("INVITE_RECEIVED"))
			.andExpect(jsonPath("$.items[0].payload.actor.displayName").value("Alex"))
			.andExpect(jsonPath("$.items[0].payload.direction").value("COACH_TO_CLIENT"));
		api.perform(get(FEED), alex)
			.andExpect(jsonPath("$.total").value(1))
			.andExpect(jsonPath("$.items[0].type").value("INVITE_ACCEPTED"))
			.andExpect(jsonPath("$.items[0].payload.actor.displayName").value("Sam"));

		api.json(put("/api/v1/me/coach-profile"), kim, "{\"specialities\":[]}").andExpect(status().isOk());
		long invite = id(api.json(post("/api/v1/invites"), kim,
				"{\"direction\":\"COACH_TO_CLIENT\",\"email\":\"" + sam.email() + "\"}"), "$.id");
		api.perform(post("/api/v1/invites/" + invite + "/decline"), sam).andExpect(status().isOk());
		api.perform(get(FEED), kim)
			.andExpect(jsonPath("$.items[0].type").value("INVITE_DECLINED"))
			.andExpect(jsonPath("$.items[0].payload.inviteId").value(invite));
	}

	@Test
	void scheduleChangesNotifyTheAuthorOrTheAthlete() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		long relationship = api.link(alex, sam);
		long weekId = weekIn(alex, planFor(alex, sam), TODAY);
		long hangs = session(alex, weekId, "Max hangs", 0);
		long later = session(alex, weekId, "Later", 3);
		session(sam, weekId, "My own", 2);

		// Only the coach's sessions notify the athlete; the athlete's own don't.
		api.perform(get(FEED).param("unreadOnly", "true"), sam)
			.andExpect(jsonPath("$.items[?(@.type == 'SESSION_ADDED')].payload.title").value(
					org.hamcrest.Matchers.containsInAnyOrder("Max hangs", "Later")))
			.andExpect(jsonPath("$.items[0].payload.actor.displayName").value("Alex"));

		long laterScheduled = scheduledId(sam, later);
		api.json(post("/api/v1/scheduled-sessions/" + laterScheduled + "/move"), sam,
				"{\"date\":\"" + TODAY.plusDays(4) + "\"}").andExpect(status().isOk());
		api.perform(get(FEED), alex)
			.andExpect(jsonPath("$.items[0].type").value("SESSION_MOVED"))
			.andExpect(jsonPath("$.items[0].payload.title").value("Later"))
			.andExpect(jsonPath("$.items[0].payload.from").value(TODAY.plusDays(3).toString()))
			.andExpect(jsonPath("$.items[0].payload.to").value(TODAY.plusDays(4).toString()))
			.andExpect(jsonPath("$.items[0].payload.actor.displayName").value("Sam"));

		Instant start = Instant.now().minus(1, ChronoUnit.MINUTES);
		long actual = id(api.json(post("/api/v1/athletes/" + sam.id() + "/actual-sessions"), sam,
				"{\"startedAt\":\"" + start + "\",\"locationType\":\"GYM\"}"), "$.session.id");
		api.json(post("/api/v1/actual-sessions/" + actual + "/links"), sam,
				"{\"scheduledSessionId\":" + scheduledId(sam, hangs) + "}").andExpect(status().isCreated());
		api.perform(get(FEED), alex)
			.andExpect(jsonPath("$.items[0].type").value("SESSION_COMPLETED"))
			.andExpect(jsonPath("$.items[0].payload.title").value("Max hangs"))
			.andExpect(jsonPath("$.items[0].payload.actualSessionId").value(actual))
			.andExpect(jsonPath("$.items[0].payload.status").value("COMPLETED"));

		// Sam ends it: Alex hears about it, and Sam is told how many upcoming sessions went (the logged one stays).
		api.perform(post("/api/v1/relationships/" + relationship + "/end"), sam).andExpect(status().isOk());
		api.perform(get(FEED), alex)
			.andExpect(jsonPath("$.items[0].type").value("RELATIONSHIP_ENDED"))
			.andExpect(jsonPath("$.items[0].payload.endedByRole").value("CLIENT"));
		api.perform(get(FEED), sam)
			.andExpect(jsonPath("$.items[0].type").value("SESSIONS_REMOVED"))
			.andExpect(jsonPath("$.items[0].payload.count").value(1))
			.andExpect(jsonPath("$.items[0].payload.actor.displayName").value("Alex"));
	}

	@Test
	void readingIsPerRecipient() throws Exception {
		TestUser sam = api.verifiedUser("Sam");
		TestUser alex = api.verifiedUser("Alex");
		api.link(alex, sam);
		long weekId = weekIn(alex, planFor(alex, sam), TODAY);
		session(alex, weekId, "One", 1);
		session(alex, weekId, "Two", 2);

		String feed = body(api.perform(get(FEED), sam).andExpect(jsonPath("$.unread").value(3)));
		long newest = ((Number) JsonPath.read(feed, "$.items[0].id")).longValue();
		api.perform(post(FEED + "/" + newest + "/read"), alex).andExpect(status().isNotFound());
		api.perform(post(FEED + "/" + newest + "/read"), sam)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.readAt").exists());
		api.perform(get(FEED).param("unreadOnly", "true"), sam)
			.andExpect(jsonPath("$.total").value(2))
			.andExpect(jsonPath("$.unread").value(2));
		api.perform(post(FEED + "/read-all"), sam).andExpect(status().isNoContent());
		api.perform(get(FEED), sam)
			.andExpect(jsonPath("$.unread").value(0))
			.andExpect(jsonPath("$.total").value(3));
		api.perform(get(FEED), alex).andExpect(jsonPath("$.unread").value(1));
	}

	private long planFor(TestUser creator, TestUser athlete) throws Exception {
		return id(api.json(post("/api/v1/athletes/" + athlete.id() + "/plans"), creator, "{\"name\":\"Plan\"}"),
				"$.plan.id");
	}

	private long weekIn(TestUser user, long planId, LocalDate start) throws Exception {
		String phase = body(api.json(post("/api/v1/plans/" + planId + "/phases"), user,
				"{\"type\":\"OTHER\",\"name\":\"Phase\"}"));
		List<Number> phaseIds = JsonPath.read(phase, "$.phases[*].id");
		String plan = body(api.json(post("/api/v1/phases/" + phaseIds.getLast() + "/weeks"), user,
				"{\"startDate\":\"" + start + "\"}"));
		List<Number> weekIds = JsonPath.read(plan, "$.phases[*].weeks[?(@.startDate == '" + start + "')].id");
		return weekIds.getFirst().longValue();
	}

	private long session(TestUser author, long weekId, String title, int dayOffset) throws Exception {
		return id(api.json(post("/api/v1/weeks/" + weekId + "/sessions"), author,
				"{\"title\":\"%s\",\"sessionType\":\"STRENGTH\",\"dayOffset\":%d}".formatted(title, dayOffset))
			.andExpect(status().isCreated()), "$.session.id");
	}

	private long scheduledId(TestUser viewer, long sessionId) throws Exception {
		return id(api.perform(get("/api/v1/sessions/" + sessionId), viewer), "$.session.scheduledSessionId");
	}

	private static long id(ResultActions result, String path) throws Exception {
		return ((Number) JsonPath.read(body(result), path)).longValue();
	}

}
