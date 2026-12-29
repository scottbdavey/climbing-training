package com.climbtraining.actual;

import com.climbtraining.actual.ActualResponses.ActualSessionDetail;
import com.climbtraining.climbing.Climb;
import com.climbtraining.climbing.ClimbService;
import com.climbtraining.common.error.ApiException;
import com.climbtraining.plan.PlanAccess;
import com.climbtraining.plan.PlanAccess.Role;
import com.climbtraining.user.User;
import com.climbtraining.user.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The climbing part of an actual session (SPEC §4.6). Only the athlete logs attempts, on their own climbs; a
 * SEND marks the climb sent as of the session's start, unless it was already sent.
 */
@Service
public class ClimbingService {

	private final UserService userService;

	private final ActualService actualService;

	private final ClimbingSessionRepository climbingSessions;

	private final ClimbingAttemptRepository attempts;

	private final ActualSessionRepository actuals;

	private final ClimbService climbs;

	private final PlanAccess access;

	private final ActualViews views;

	public ClimbingService(UserService userService, ActualService actualService,
			ClimbingSessionRepository climbingSessions, ClimbingAttemptRepository attempts,
			ActualSessionRepository actuals, ClimbService climbs, PlanAccess access, ActualViews views) {
		this.userService = userService;
		this.actualService = actualService;
		this.climbingSessions = climbingSessions;
		this.attempts = attempts;
		this.actuals = actuals;
		this.climbs = climbs;
		this.access = access;
		this.views = views;
	}

	@Transactional
	public ActualSessionDetail upsert(Long userId, Long actualId, ActualRequests.UpsertClimbing request) {
		User viewer = userService.getCurrent(userId);
		ActualSession actual = actualService.findWritable(viewer, actualId);
		ClimbingSession climbing = actual.climbing();
		climbing.setDisciplineFocus(request.disciplineFocus());
		climbing.setNotes(request.notes() == null || request.notes().isBlank() ? null : request.notes().trim());
		actuals.flush();
		return views.detail(actual, viewer, Role.ATHLETE);
	}

	@Transactional
	public ActualSessionDetail addAttempt(Long userId, Long climbingSessionId, ActualRequests.CreateAttempt request) {
		User viewer = userService.getCurrent(userId);
		ClimbingSession climbing = findWritable(viewer, climbingSessionId);
		Climb climb = request.climbId() != null ? climbs.findOwned(viewer, request.climbId())
				: climbs.createFor(viewer, request.climb());
		ClimbingAttempt attempt = climbing.addAttempt(new ClimbingAttempt(climbing, climb,
				climbing.nextAttemptNumber(), request.style(), request.result()));
		attempt.setHighpointPct(request.highpointPct());
		attempt.setRestBeforeSeconds(request.restBeforeSeconds());
		attempt.setRpe(request.rpe());
		attempt.setNotes(blankToNull(request.notes()));
		recordSend(attempt);
		climbingSessions.flush();
		return views.detail(climbing.getActualSession(), viewer, Role.ATHLETE);
	}

	@Transactional
	public ActualSessionDetail updateAttempt(Long userId, Long attemptId, ActualRequests.UpdateAttempt request) {
		User viewer = userService.getCurrent(userId);
		ClimbingAttempt attempt = findWritableAttempt(viewer, attemptId);
		if (request.style() != null) {
			attempt.setStyle(request.style());
		}
		if (request.result() != null) {
			attempt.setResult(request.result());
		}
		if (request.highpointPct() != null) {
			attempt.setHighpointPct(request.highpointPct().orElse(null));
		}
		if (request.restBeforeSeconds() != null) {
			attempt.setRestBeforeSeconds(request.restBeforeSeconds().orElse(null));
		}
		if (request.rpe() != null) {
			attempt.setRpe(request.rpe().orElse(null));
		}
		if (request.notes() != null) {
			attempt.setNotes(blankToNull(request.notes().orElse(null)));
		}
		recordSend(attempt);
		attempts.flush();
		return views.detail(attempt.getClimbingSession().getActualSession(), viewer, Role.ATHLETE);
	}

	/** Remaining attempts are renumbered. A climb's sent date is left as it was; edit the climb to clear it. */
	@Transactional
	public ActualSessionDetail deleteAttempt(Long userId, Long attemptId) {
		User viewer = userService.getCurrent(userId);
		ClimbingAttempt attempt = findWritableAttempt(viewer, attemptId);
		ClimbingSession climbing = attempt.getClimbingSession();
		climbing.removeAttempt(attempt);
		climbingSessions.flush();
		return views.detail(climbing.getActualSession(), viewer, Role.ATHLETE);
	}

	private static void recordSend(ClimbingAttempt attempt) {
		if (attempt.isSend()) {
			attempt.getClimb().recordSend(attempt.getClimbingSession().getActualSession().getStartedAt());
		}
	}

	private ClimbingSession findWritable(User viewer, Long climbingSessionId) {
		ClimbingSession climbing = climbingSessions.findById(climbingSessionId)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "climbing-session-not-found",
					"Climbing session not found."));
		ActualService.requireAthlete(access.roleFor(viewer, climbing.getActualSession().getAthlete(),
				"climbing-session-not-found", "Climbing session not found."));
		return climbing;
	}

	private ClimbingAttempt findWritableAttempt(User viewer, Long attemptId) {
		ClimbingAttempt attempt = attempts.findById(attemptId)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "attempt-not-found", "Attempt not found."));
		ActualService.requireAthlete(access.roleFor(viewer,
				attempt.getClimbingSession().getActualSession().getAthlete(), "attempt-not-found",
				"Attempt not found."));
		return attempt;
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

}
