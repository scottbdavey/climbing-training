package com.climbtraining.actual;

import com.climbtraining.actual.ActualResponses.ActualExerciseResponse;
import com.climbtraining.actual.ActualResponses.ActualSessionDetail;
import com.climbtraining.actual.ActualResponses.ActualSessionSummary;
import com.climbtraining.actual.ActualResponses.ActualSetResponse;
import com.climbtraining.actual.ActualResponses.DetailLevel;
import com.climbtraining.actual.ActualResponses.LinkResponse;
import com.climbtraining.actual.ActualResponses.AttemptResponse;
import com.climbtraining.actual.ActualResponses.ClimbingResponse;
import com.climbtraining.climbing.ClimbResponses.ClimbGrade;
import com.climbtraining.climbing.ClimbResponses.ClimbResponse;
import com.climbtraining.exercise.Exercise;
import com.climbtraining.gym.GymResponses.GymSummary;
import com.climbtraining.reference.Grade;
import com.climbtraining.reference.GradeConverter;
import java.util.Comparator;
import com.climbtraining.plan.PlanAccess;
import com.climbtraining.plan.PlanAccess.Role;
import com.climbtraining.plan.PlanResponses.ExerciseRef;
import com.climbtraining.plan.PlannedSession;
import com.climbtraining.plan.ScheduledSession;
import com.climbtraining.user.User;
import java.util.List;
import org.springframework.stereotype.Component;

/** Builds actual-session responses at the detail level the viewer is allowed (SPEC §6.1). */
@Component
class ActualViews {

	private final PlanAccess access;

	private final GradeConverter grades;

	ActualViews(PlanAccess access, GradeConverter grades) {
		this.access = access;
		this.grades = grades;
	}

	private ClimbingResponse climbing(ClimbingSession climbing, User viewer) {
		if (climbing == null) {
			return null;
		}
		GradeConverter.ForViewer display = grades.forViewer(viewer);
		List<ClimbingAttempt> attempts = climbing.getAttempts();
		Grade hardest = attempts.stream()
			.filter(ClimbingAttempt::isSend)
			.map(a -> a.getClimb().getGrade())
			.max(Comparator.comparing(Grade::getNormalizedDifficulty))
			.orElse(null);
		return new ClimbingResponse(climbing.getId(), climbing.getDisciplineFocus(), climbing.getNotes(),
				attempts.size(), (int) attempts.stream().filter(ClimbingAttempt::isSend).count(),
				ClimbGrade.from(hardest, display),
				attempts.stream()
					.map(a -> new AttemptResponse(a.getId(), a.getAttemptNumber(),
							ClimbResponse.from(a.getClimb(), display), a.getStyle(), a.getResult(),
							a.getHighpointPct(), a.getRestBeforeSeconds(), a.getRpe(), a.getNotes()))
					.toList());
	}

	ActualSessionSummary summary(ActualSession actual, User viewer, Role role) {
		Visible visible = visible(actual, viewer, role);
		return summary(actual, visible);
	}

	ActualSessionDetail detail(ActualSession actual, User viewer, Role role) {
		Visible visible = visible(actual, viewer, role);
		boolean full = visible.level == DetailLevel.FULL;
		return new ActualSessionDetail(summary(actual, visible), full ? GymSummary.from(actual.getGym()) : null,
				full ? actual.getLocationText() : null,
				full ? actual.getFelt() : null, full ? actual.getNotes() : null,
				visible.links.stream().map(ActualViews::link).toList(),
				visible.exercises.stream().map(ActualViews::exercise).toList(),
				visible.level == DetailLevel.BUSY_BLOCK ? null : climbing(actual.getClimbing(), viewer),
				actual.getVersion());
	}

	private static ActualSessionSummary summary(ActualSession actual, Visible visible) {
		return new ActualSessionSummary(actual.getId(), visible.level, actual.getLocalDate(), actual.getStartedAt(),
				actual.getEndedAt(), actual.getDurationMinutes(), actual.getTimezone(), actual.getLocationType(),
				actual.getSessionRpe(), visible.links.size(), visible.exercises.size());
	}

	/** Coaches see only what belongs to sessions they can see in full. */
	private Visible visible(ActualSession actual, User viewer, Role role) {
		if (role == Role.ATHLETE) {
			return new Visible(DetailLevel.FULL, actual.getLinks(), actual.getExercises());
		}
		List<ActualSessionLink> links = actual.getLinks()
			.stream()
			.filter(link -> isFullFor(viewer, role, link.getScheduledSession().getPlannedSession()))
			.toList();
		if (links.isEmpty()) {
			return new Visible(DetailLevel.BUSY_BLOCK, List.of(), List.of());
		}
		List<ActualExercise> exercises = actual.getExercises()
			.stream()
			.filter(e -> e.getPrescription() != null && isFullFor(viewer, role, e.getPrescription().getSession()))
			.toList();
		return new Visible(DetailLevel.LINKED, links, exercises);
	}

	private boolean isFullFor(User viewer, Role role, PlannedSession session) {
		return access.detailLevel(viewer, role, session) == PlanAccess.DetailLevel.FULL;
	}

	private record Visible(DetailLevel level, List<ActualSessionLink> links, List<ActualExercise> exercises) {

	}

	private static LinkResponse link(ActualSessionLink link) {
		ScheduledSession scheduled = link.getScheduledSession();
		PlannedSession planned = scheduled.getPlannedSession();
		return new LinkResponse(scheduled.getId(), planned.getId(), planned.getTitle(), planned.getSessionType(),
				scheduled.getScheduledDate(), scheduled.getStatus(), link.getLinkedAt());
	}

	static ActualExerciseResponse exercise(ActualExercise e) {
		return new ActualExerciseResponse(e.getId(), e.getSequence(), ref(e.getExercise()),
				e.getPrescription() == null ? null : e.getPrescription().getId(),
				e.getPrescription() == null ? null : e.getPrescription().getSession().getScheduled().getId(),
				ref(e.getSubstitutedFor()), e.getImplement() == null ? null : e.getImplement().getCode(), e.getNotes(),
				e.getSets().stream().map(ActualViews::set).toList());
	}

	static ActualSetResponse set(ActualSet set) {
		return new ActualSetResponse(set.getId(), set.getSetNumber(),
				set.getPrescriptionSet() == null ? null : set.getPrescriptionSet().getId(), set.getPerformance(),
				set.getRestAfterSeconds(), set.isCompleted(), set.getFailureNote());
	}

	static ExerciseRef ref(Exercise exercise) {
		return exercise == null ? null : new ExerciseRef(exercise.getId(), exercise.getSlug(), exercise.getName());
	}

}
