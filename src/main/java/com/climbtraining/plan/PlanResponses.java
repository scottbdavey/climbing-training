package com.climbtraining.plan;

import com.climbtraining.performance.LoadResolver;
import com.climbtraining.performance.LoadResolver.ResolvedLoad;
import com.climbtraining.plan.PlanAccess.DetailLevel;
import com.climbtraining.reference.ReferenceDataResponses.GradeRef;
import com.climbtraining.user.User;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;

public final class PlanResponses {

	private PlanResponses() {
	}

	public record UserRef(Long id, String displayName) {

		static UserRef from(User user) {
			return user == null ? null : new UserRef(user.getId(), user.getDisplayName());
		}

	}

	public record Ref(Long id, String name) {

	}

	public record FocusAdaptation(String code, String name, int priority) {

	}

	/** {@code startDate}/{@code endDate} are derived from the plan's weeks; null until it has any. */
	public record PlanSummary(Long id, String name, PlanStatus status, UserRef owner, UserRef createdBy, Ref goal,
			Ref event, LocalDate startDate, LocalDate endDate, Instant createdAt) {

		static PlanSummary from(TrainingPlan plan) {
			List<TrainingWeek> weeks = plan.weeks();
			return new PlanSummary(plan.getId(), plan.getName(), plan.getStatus(), UserRef.from(plan.getOwner()),
					UserRef.from(plan.getCreatedBy()),
					plan.getGoal() == null ? null : new Ref(plan.getGoal().getId(), plan.getGoal().getTitle()),
					plan.getEvent() == null ? null : new Ref(plan.getEvent().getId(), plan.getEvent().getName()),
					weeks.stream().map(TrainingWeek::getStartDate).min(Comparator.naturalOrder()).orElse(null),
					weeks.stream().map(TrainingWeek::getEndDate).max(Comparator.naturalOrder()).orElse(null),
					plan.getCreatedAt());
		}

	}

	/** {@code version} changes with every edit to the plan or its structure (SPEC §7.6). */
	public record PlanDetail(PlanSummary plan, String description, String timezone, boolean canEditStructure,
			List<PhaseResponse> phases, int version) {

	}

	public record PhaseResponse(Long id, PhaseType type, String name, int sequence, String notes,
			List<FocusAdaptation> focusAdaptations, List<WeekResponse> weeks) {

	}

	/** {@code weekNumber} is the week's 1-based position by date across the whole plan. */
	public record WeekResponse(Long id, int weekNumber, LocalDate startDate, LocalDate endDate, String intent,
			String notes, List<SessionSummary> sessions) {

	}

	/**
	 * Busy blocks (another coach's session) carry only date, time, type, intensity and duration; the other
	 * fields are null (SPEC §6.1).
	 */
	public record SessionSummary(Long id, Long scheduledSessionId, DetailLevel detailLevel, LocalDate date,
			LocalTime scheduledTime,
			int dayOffset, SessionType sessionType, Integer intensity, Integer estimatedDurationMin,
			SessionStatus status, boolean locked, String title, UserRef author, CancelReason cancelReason) {

	}

	public record SessionDetail(SessionSummary session, Long planId, Long weekId, String timezone,
			ScheduledStatus scheduledStatus, LocalDate originalDate, String coachNotes,
			List<PrescriptionResponse> prescriptions, int version) {

	}

	/**
	 * One calendar entry; {@code id} is the scheduled session's id. Busy blocks carry only date, time, type,
	 * intensity, duration and status; the other fields are null (SPEC §6.1). {@code weekStart}/{@code weekEnd}
	 * bound where the athlete may move it.
	 */
	public record ScheduleEntry(Long id, Long sessionId, Long planId, LocalDate weekStart, LocalDate weekEnd,
			DetailLevel detailLevel, LocalDate date,
			LocalTime scheduledTime, ScheduledStatus status, SessionType sessionType, Integer intensity,
			Integer estimatedDurationMin, boolean locked, String title, UserRef author, LocalDate originalDate,
			UserRef movedBy, Instant movedAt, int version) {

	}

	/** Dates are local to the athlete's {@code timezone} (SPEC §7.1). */
	public record ScheduleResponse(Long athleteId, String timezone, LocalDate from, LocalDate to,
			List<ScheduleEntry> sessions) {

	}

	public record ExerciseRef(Long id, String slug, String name) {

	}

	/** {@code resolved} gives percentage loads in kg for this athlete (SPEC §4.12); null for other loads. */
	public record SetResponse(Long id, int setNumber, Dose dose, Integer restAfterSeconds, ResolvedLoad resolved) {

		static SetResponse from(PrescriptionSet set, ExercisePrescription p, LoadResolver.ForAthlete loads) {
			return new SetResponse(set.getId(), set.getSetNumber(), set.getDose(), set.getRestAfterSeconds(),
					resolve(p, set.getDose(), loads));
		}

	}

	public record PrescriptionResponse(Long id, int sequence, ExerciseRef exercise, String implement, String notes,
			Integer sets, Dose defaults, ResolvedLoad resolvedDefaults, Integer restBetweenRepsSeconds,
			Integer restBetweenSetsSeconds, GradeRef targetGrade, List<SetResponse> prescribedSets) {

		static PrescriptionResponse from(ExercisePrescription p, LoadResolver.ForAthlete loads) {
			return new PrescriptionResponse(p.getId(), p.getSequence(),
					new ExerciseRef(p.getExercise().getId(), p.getExercise().getSlug(), p.getExercise().getName()),
					p.getImplement() == null ? null : p.getImplement().getCode(), p.getNotes(), p.getSetCount(),
					p.getDefaults(), resolve(p, p.getDefaults(), loads), p.getRestBetweenRepsSeconds(),
					p.getRestBetweenSetsSeconds(), GradeRef.from(p.getTargetGrade()),
					p.getSets().stream().map(set -> SetResponse.from(set, p, loads)).toList());
		}

	}

	private static ResolvedLoad resolve(ExercisePrescription p, Dose dose, LoadResolver.ForAthlete loads) {
		return loads.resolve(p.getExercise(), dose.loadType(), dose.loadValue(), new LoadResolver.Conditions(
				dose.edgeMm(), dose.gripType(), dose.durationSeconds(), dose.reps()));
	}

}
