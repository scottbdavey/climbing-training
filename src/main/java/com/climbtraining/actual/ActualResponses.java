package com.climbtraining.actual;

import com.climbtraining.climbing.ClimbDiscipline;
import com.climbtraining.climbing.ClimbResponses.ClimbGrade;
import com.climbtraining.climbing.ClimbResponses.ClimbResponse;
import com.climbtraining.gym.GymResponses.GymSummary;
import com.climbtraining.plan.Dose;
import java.math.BigDecimal;
import com.climbtraining.plan.PlanResponses.ExerciseRef;
import com.climbtraining.plan.PlanResponses.UserRef;
import com.climbtraining.plan.ScheduledStatus;
import com.climbtraining.plan.SessionType;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class ActualResponses {

	private ActualResponses() {
	}

	/**
	 * What a viewer may see of an actual session (SPEC §6.1). The athlete sees everything. A coach sees the
	 * links and exercises belonging to sessions they can see in full ({@code LINKED}); anything else is a busy
	 * block: date, times, location type and RPE.
	 */
	public enum DetailLevel {

		FULL, LINKED, BUSY_BLOCK

	}

	public record ActualSessionSummary(Long id, DetailLevel detailLevel, LocalDate localDate, Instant startedAt,
			Instant endedAt, Integer durationMinutes, String timezone, LocationType locationType, Integer sessionRpe,
			int linkCount, int exerciseCount) {

	}

	/** {@code gym}, {@code locationText}, {@code felt} and {@code notes} are the athlete's only. */
	public record ActualSessionDetail(ActualSessionSummary session, GymSummary gym, String locationText, Integer felt,
			String notes,
			List<LinkResponse> links, List<ActualExerciseResponse> exercises, ClimbingResponse climbing,
			int version) {

	}

	/**
	 * The climbing part, if any (SPEC §4.6). Coaches see it when the session is linked to one of theirs.
	 * {@code hardestSend} compares normalized difficulty, so only within one scale.
	 */
	public record ClimbingResponse(Long id, ClimbDiscipline disciplineFocus, String notes, int attemptCount,
			int sendCount, ClimbGrade hardestSend, List<AttemptResponse> attempts) {

	}

	public record AttemptResponse(Long id, int attemptNumber, ClimbResponse climb, AttemptStyle style,
			AttemptResult result, Integer highpointPct, Integer restBeforeSeconds, BigDecimal rpe, String notes) {

	}

	public record LinkResponse(Long scheduledSessionId, Long plannedSessionId, String title, SessionType sessionType,
			LocalDate date, ScheduledStatus status, Instant linkedAt) {

	}

	/** {@code substitutedFor} is the prescribed exercise when a different one was done. */
	public record ActualExerciseResponse(Long id, int sequence, ExerciseRef exercise, Long prescriptionId,
			Long scheduledSessionId, ExerciseRef substitutedFor, String implement, String notes,
			List<ActualSetResponse> sets) {

	}

	/** {@code prescriptionSetId} null = an extra set that wasn't prescribed. */
	public record ActualSetResponse(Long id, int setNumber, Long prescriptionSetId, Performance performance,
			Integer restAfterSeconds, boolean completed, String failureNote) {

	}

	/**
	 * A scheduled session this actual may satisfy. Same-day sessions come first; {@code exerciseMatch} is the
	 * share of the session's prescribed exercises already logged (0–1).
	 */
	public record SuggestedLink(Long scheduledSessionId, Long plannedSessionId, String title, SessionType sessionType,
			LocalDate date, UserRef author, boolean sameDay, double exerciseMatch) {

	}

	/**
	 * Prescribed vs actual for one scheduled session (SPEC §4.5). Counts cover the whole session;
	 * {@code actualSessionId} is null until it is linked.
	 */
	public record ComplianceResponse(Long scheduledSessionId, Long plannedSessionId, ScheduledStatus status,
			Long actualSessionId, int prescribedSets, int loggedSets, int missingSets, int extraSets,
			List<PrescriptionCompliance> prescriptions) {

	}

	/** {@code substitutedWith} lists exercises done instead of the prescribed one. */
	public record PrescriptionCompliance(Long prescriptionId, ExerciseRef exercise, List<ExerciseRef> substitutedWith,
			List<SetCompliance> sets, List<ActualSetResponse> extraSets) {

	}

	/** {@code actual} is null when the prescribed set wasn't logged. */
	public record SetCompliance(Long prescriptionSetId, int setNumber, Dose prescribed,
			Integer prescribedRestAfterSeconds, ActualSetResponse actual) {

	}

}
