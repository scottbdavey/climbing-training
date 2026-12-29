package com.climbtraining.plan;

import com.climbtraining.performance.LoadResolver;
import com.climbtraining.plan.PlanAccess.DetailLevel;
import com.climbtraining.plan.PlanAccess.Role;
import com.climbtraining.plan.PlanResponses.FocusAdaptation;
import com.climbtraining.plan.PlanResponses.PhaseResponse;
import com.climbtraining.plan.PlanResponses.PlanDetail;
import com.climbtraining.plan.PlanResponses.PlanSummary;
import com.climbtraining.plan.PlanResponses.PrescriptionResponse;
import com.climbtraining.plan.PlanResponses.ScheduleEntry;
import com.climbtraining.plan.PlanResponses.SessionDetail;
import com.climbtraining.plan.PlanResponses.SessionSummary;
import com.climbtraining.plan.PlanResponses.UserRef;
import com.climbtraining.plan.PlanResponses.WeekResponse;
import com.climbtraining.user.User;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Builds plan and session responses at the detail level the viewer is allowed (SPEC §6.1). */
@Component
class PlanViews {

	private final PlanAccess access;

	private final LoadResolver loads;

	PlanViews(PlanAccess access, LoadResolver loads) {
		this.access = access;
		this.loads = loads;
	}

	PlanDetail plan(TrainingPlan plan, User viewer, Role role) {
		LocalDate today = access.athleteToday(plan);
		Map<Long, Integer> weekNumbers = new HashMap<>();
		List<TrainingWeek> byDate = plan.weeks()
			.stream()
			.sorted(Comparator.comparing(TrainingWeek::getStartDate))
			.toList();
		for (int i = 0; i < byDate.size(); i++) {
			weekNumbers.put(byDate.get(i).getId(), i + 1);
		}
		List<PhaseResponse> phases = plan.getPhases()
			.stream()
			.sorted(Comparator.comparingInt(TrainingPhase::getSequence))
			.map(phase -> new PhaseResponse(phase.getId(), phase.getType(), phase.getName(), phase.getSequence(),
					phase.getNotes(), focus(phase),
					phase.getWeeks()
						.stream()
						.sorted(Comparator.comparing(TrainingWeek::getStartDate))
						.map(week -> new WeekResponse(week.getId(), weekNumbers.get(week.getId()),
								week.getStartDate(), week.getEndDate(), week.getIntent(), week.getNotes(),
								week.getSessions()
									.stream()
									.sorted(Comparator.comparing(PlannedSession::getDate)
										.thenComparing(PlannedSession::getId))
									.map(session -> summary(session, viewer, role, today))
									.toList()))
						.toList()))
			.toList();
		return new PlanDetail(PlanSummary.from(plan), plan.getDescription(), plan.getOwner().getTimezone(),
				access.canEditStructure(viewer, plan, role), phases, plan.getVersion());
	}

	SessionSummary summary(PlannedSession session, User viewer, Role role, LocalDate today) {
		ScheduledSession scheduled = session.getScheduled();
		boolean full = access.detailLevel(viewer, role, session) == DetailLevel.FULL;
		return new SessionSummary(session.getId(), scheduled.getId(),
				full ? DetailLevel.FULL : DetailLevel.BUSY_BLOCK, scheduled.getScheduledDate(),
				scheduled.getScheduledTime(), session.getPlannedDayOffset(), session.getSessionType(),
				session.getIntensity(), session.getEstimatedDurationMin(), session.getStatus(), session.isLocked(today),
				full ? session.getTitle() : null, full ? UserRef.from(session.getAuthor()) : null,
				full ? session.getCancelReason() : null);
	}

	SessionDetail session(PlannedSession session, User viewer, Role role) {
		TrainingPlan plan = session.getWeek().getPhase().getPlan();
		SessionSummary summary = summary(session, viewer, role, access.athleteToday(plan));
		boolean full = summary.detailLevel() == DetailLevel.FULL;
		ScheduledSession scheduled = session.getScheduled();
		LoadResolver.ForAthlete athleteLoads = loads.forAthlete(plan.getOwner());
		return new SessionDetail(summary, plan.getId(), session.getWeek().getId(), scheduled.getTimezone(),
				scheduled.getStatus(), full ? scheduled.getOriginalDate() : null,
				full ? session.getCoachNotes() : null,
				full ? session.getPrescriptions()
					.stream()
					.map(p -> PrescriptionResponse.from(p, athleteLoads))
					.toList() : null, session.getVersion());
	}

	ScheduleEntry scheduleEntry(ScheduledSession scheduled, User viewer, Role role, LocalDate today) {
		PlannedSession session = scheduled.getPlannedSession();
		boolean full = access.detailLevel(viewer, role, session) == DetailLevel.FULL;
		TrainingWeek week = session.getWeek();
		return new ScheduleEntry(scheduled.getId(), session.getId(), week.getPhase().getPlan().getId(),
				week.getStartDate(), week.getEndDate(), full ? DetailLevel.FULL : DetailLevel.BUSY_BLOCK,
				scheduled.getScheduledDate(), scheduled.getScheduledTime(), scheduled.getStatus(),
				session.getSessionType(), session.getIntensity(), session.getEstimatedDurationMin(),
				session.isLocked(today), full ? session.getTitle() : null,
				full ? UserRef.from(session.getAuthor()) : null, full ? scheduled.getOriginalDate() : null,
				full ? UserRef.from(scheduled.getMovedBy()) : null, full ? scheduled.getMovedAt() : null,
				scheduled.getVersion());
	}

	private static List<FocusAdaptation> focus(TrainingPhase phase) {
		return phase.getFocusAdaptations()
			.stream()
			.map(a -> new FocusAdaptation(a.getAdaptation().getCode(), a.getAdaptation().getName(), a.getPriority()))
			.sorted(Comparator.comparingInt(FocusAdaptation::priority).thenComparing(FocusAdaptation::code))
			.toList();
	}

}
