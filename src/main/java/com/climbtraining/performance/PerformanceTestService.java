package com.climbtraining.performance;

import com.climbtraining.coaching.PermissionService;
import com.climbtraining.common.error.ApiException;
import com.climbtraining.exercise.ExerciseService;
import com.climbtraining.performance.PerformanceResponses.TestResponse;
import com.climbtraining.user.User;
import com.climbtraining.user.UserRepository;
import com.climbtraining.user.UserService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Performance tests (SPEC §4.12). The athlete reads and writes all of theirs; active coaches read them and
 * record new ones, and may change or delete the ones they recorded.
 */
@Service
public class PerformanceTestService {

	private final UserService userService;

	private final UserRepository users;

	private final PermissionService permissions;

	private final PerformanceTestRepository tests;

	private final ExerciseService exercises;

	private final JdbcTemplate jdbc;

	private final Clock clock;

	public PerformanceTestService(UserService userService, UserRepository users, PermissionService permissions,
			PerformanceTestRepository tests, ExerciseService exercises, JdbcTemplate jdbc, Clock clock) {
		this.userService = userService;
		this.users = users;
		this.permissions = permissions;
		this.tests = tests;
		this.exercises = exercises;
		this.jdbc = jdbc;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<TestResponse> list(Long userId, Long athleteId, Long exerciseId) {
		User viewer = userService.getCurrent(userId);
		User athlete = findAthlete(viewer, athleteId);
		return tests.findForAthlete(athlete.getId(), exerciseId).stream().map(TestResponse::from).toList();
	}

	@Transactional
	public TestResponse create(Long userId, Long athleteId, PerformanceRequests.CreateTest request) {
		User viewer = userService.getCurrent(userId);
		User athlete = findAthlete(viewer, athleteId);
		requireNotFuture(request.testedOn(), athlete);
		PerformanceTest test = new PerformanceTest(athlete, exercises.findUsable(request.exerciseId(), viewer),
				request.testedOn(), viewer);
		test.setEdgeMm(request.edgeMm());
		test.setGripType(request.gripType());
		test.setDurationSeconds(request.durationSeconds());
		test.setReps(request.reps());
		test.setLoad(request.loadType(), request.loadValue());
		test.setBodyWeightKgAtTest(request.bodyWeightKgAtTest() != null ? request.bodyWeightKgAtTest()
				: athlete.getBodyWeightKg());
		test.setNotes(blankToNull(request.notes()));
		if (request.actualSessionId() != null) {
			requireOwnActualSession(athlete, request.actualSessionId());
			test.setActualSessionId(request.actualSessionId());
		}
		tests.saveAndFlush(test);
		return TestResponse.from(test);
	}

	@Transactional
	public TestResponse update(Long userId, Long testId, PerformanceRequests.UpdateTest request) {
		User viewer = userService.getCurrent(userId);
		PerformanceTest test = findChangeable(viewer, testId);
		if (request.testedOn() != null) {
			requireNotFuture(request.testedOn(), test.getAthlete());
			test.setTestedOn(request.testedOn());
		}
		if (request.edgeMm() != null) {
			test.setEdgeMm(request.edgeMm().orElse(null));
		}
		if (request.gripType() != null) {
			test.setGripType(request.gripType().orElse(null));
		}
		if (request.durationSeconds() != null) {
			test.setDurationSeconds(request.durationSeconds().orElse(null));
		}
		if (request.reps() != null) {
			test.setReps(request.reps().orElse(null));
		}
		if (request.loadType() != null) {
			test.setLoad(request.loadType(), request.loadValue());
		}
		if (request.notes() != null) {
			test.setNotes(blankToNull(request.notes().orElse(null)));
		}
		tests.flush();
		return TestResponse.from(test);
	}

	@Transactional
	public void delete(Long userId, Long testId) {
		User viewer = userService.getCurrent(userId);
		tests.delete(findChangeable(viewer, testId));
	}

	/** The athlete, or the coach who recorded it while still coaching the athlete. */
	private PerformanceTest findChangeable(User viewer, Long testId) {
		PerformanceTest test = tests.findById(testId)
			.filter(t -> visibleTo(viewer, t.getAthlete()))
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "performance-test-not-found",
					"Performance test not found."));
		if (!Objects.equals(test.getAthlete().getId(), viewer.getId()) && !test.isRecordedBy(viewer)) {
			throw new ApiException(HttpStatus.FORBIDDEN, "not-test-recorder",
					"Only the athlete or the coach who recorded a test can change it.");
		}
		return test;
	}

	private User findAthlete(User viewer, Long athleteId) {
		return users.findById(athleteId)
			.filter(User::isActive)
			.filter(athlete -> visibleTo(viewer, athlete))
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "athlete-not-found", "Athlete not found."));
	}

	private boolean visibleTo(User viewer, User athlete) {
		return Objects.equals(viewer.getId(), athlete.getId())
				|| permissions.isActiveCoachOf(viewer.getId(), athlete.getId());
	}

	private void requireNotFuture(LocalDate testedOn, User athlete) {
		if (testedOn.isAfter(LocalDate.now(clock.withZone(ZoneId.of(athlete.getTimezone()))))) {
			throw unprocessable("date-in-future", "Tests can't be recorded for a future date.");
		}
	}

	/** Checked with SQL so this module needn't depend on actual sessions. */
	private void requireOwnActualSession(User athlete, Long actualSessionId) {
		Integer count = jdbc.queryForObject(
				"select count(*) from actual_session where id = ? and athlete_user_id = ?", Integer.class,
				actualSessionId, athlete.getId());
		if (count == null || count == 0) {
			throw unprocessable("unknown-actual-session", "Actual session " + actualSessionId + " does not exist.");
		}
	}

	private static ApiException unprocessable(String type, String detail) {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, type, detail);
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

}
