package com.climbtraining.plan;

import static com.climbtraining.plan.PlanService.unprocessable;

import com.climbtraining.common.error.ApiException;
import com.climbtraining.common.error.StaleVersion;
import com.climbtraining.plan.PlanAccess.Role;
import com.climbtraining.plan.PlanResponses.ScheduleEntry;
import com.climbtraining.plan.PlanResponses.ScheduleResponse;
import com.climbtraining.user.User;
import com.climbtraining.user.UserRepository;
import com.climbtraining.user.UserService;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The athlete's calendar across all plans, plus moving and skipping sessions on it (SPEC §4.4). The author
 * may move a session to any date in the plan's weeks; the athlete may move anyone's session within its week.
 */
@Service
public class ScheduleService {

	static final int MAX_RANGE_DAYS = 366;

	private final UserService userService;

	private final UserRepository users;

	private final ScheduledSessionRepository scheduledSessions;

	private final PlanAccess access;

	private final PlanViews views;

	private final Clock clock;

	private final ApplicationEventPublisher events;

	public ScheduleService(UserService userService, UserRepository users,
			ScheduledSessionRepository scheduledSessions, PlanAccess access, PlanViews views, Clock clock,
			ApplicationEventPublisher events) {
		this.userService = userService;
		this.users = users;
		this.scheduledSessions = scheduledSessions;
		this.access = access;
		this.views = views;
		this.clock = clock;
		this.events = events;
	}

	/** Cancelled sessions are left off; other coaches' sessions are busy blocks. */
	@Transactional(readOnly = true)
	public ScheduleResponse calendar(Long userId, Long athleteId, LocalDate from, LocalDate to) {
		User viewer = userService.getCurrent(userId);
		User athlete = users.findById(athleteId)
			.filter(User::isActive)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "athlete-not-found", "Athlete not found."));
		Role role = access.roleFor(viewer, athlete, "athlete-not-found", "Athlete not found.");
		if (to.isBefore(from)) {
			throw unprocessable("invalid-range", "'to' must not be before 'from'.");
		}
		if (ChronoUnit.DAYS.between(from, to) >= MAX_RANGE_DAYS) {
			throw unprocessable("range-too-long", "The schedule can cover at most " + MAX_RANGE_DAYS + " days.");
		}
		LocalDate today = access.athleteToday(athlete);
		return new ScheduleResponse(athlete.getId(), athlete.getTimezone(), from, to,
				scheduledSessions.findCalendar(athlete.getId(), from, to)
					.stream()
					.map(scheduled -> views.scheduleEntry(scheduled, viewer, role, today))
					.toList());
	}

	/**
	 * Moves a session to {@code request.date()}. The athlete can't take another author's session out of its
	 * week ({@code 422 reschedule-outside-week}); the author re-plans it, re-parenting it to another week of
	 * the plan if needed.
	 */
	@Transactional
	public ScheduleEntry move(Long userId, Long scheduledSessionId, PlanRequests.MoveSession request) {
		User viewer = userService.getCurrent(userId);
		ScheduledSession scheduled = find(scheduledSessionId);
		PlannedSession session = scheduled.getPlannedSession();
		TrainingPlan plan = session.getWeek().getPhase().getPlan();
		Role role = roleFor(viewer, plan);
		boolean author = session.isAuthoredBy(viewer);
		if (!author && role != Role.ATHLETE) {
			throw SessionService.forbiddenNotAuthor();
		}
		access.requireChangeable(session, plan);
		requireScheduled(scheduled, "Only scheduled sessions can be moved.");
		StaleVersion.check(request.version(), scheduled.getVersion());
		LocalDate today = access.athleteToday(plan);
		LocalDate date = request.date();
		if (date.isBefore(today)) {
			throw unprocessable("date-in-past", "Sessions can't be moved to a date that has already passed.");
		}
		if (author) {
			TrainingWeek target = plan.weeks()
				.stream()
				.filter(week -> week.contains(date))
				.findFirst()
				.orElseThrow(() -> unprocessable("date-outside-plan", "No week of this plan covers " + date + "."));
			session.replanTo(target, date);
		}
		else if (!session.getWeek().contains(date)) {
			throw unprocessable("reschedule-outside-week", "Sessions can only be moved within their week ("
					+ session.getWeek().getStartDate() + " to " + session.getWeek().getEndDate() + ").");
		}
		LocalDate from = scheduled.getScheduledDate();
		scheduled.moveTo(date, request.time() != null ? request.time() : scheduled.getScheduledTime(), viewer,
				clock.instant());
		if (!author && session.getAuthor() != null && !from.equals(date)) {
			events.publishEvent(new SessionEvents.SessionMoved(session.getId(), plan.getOwner().getId(),
					session.getAuthor().getId(), from, date));
		}
		scheduledSessions.flush();
		return views.scheduleEntry(scheduled, viewer, role, today);
	}

	/**
	 * Only the athlete skips, and skipping again is a no-op. Past sessions can be skipped even though they are
	 * locked against edits: "I missed yesterday's session" is the main use.
	 */
	@Transactional
	public ScheduleEntry skip(Long userId, Long scheduledSessionId) {
		User viewer = userService.getCurrent(userId);
		ScheduledSession scheduled = find(scheduledSessionId);
		PlannedSession session = scheduled.getPlannedSession();
		TrainingPlan plan = session.getWeek().getPhase().getPlan();
		Role role = roleFor(viewer, plan);
		if (role != Role.ATHLETE) {
			throw new ApiException(HttpStatus.FORBIDDEN, "skip-forbidden", "Only the athlete can skip a session.");
		}
		if (!session.isActive()) {
			throw new ApiException(HttpStatus.CONFLICT, "session-cancelled", "This session has been cancelled.");
		}
		if (scheduled.getStatus() != ScheduledStatus.SKIPPED) {
			requireScheduled(scheduled, "Only scheduled sessions can be skipped.");
			scheduled.skip();
			scheduledSessions.flush();
		}
		return views.scheduleEntry(scheduled, viewer, role, access.athleteToday(plan));
	}

	private ScheduledSession find(Long scheduledSessionId) {
		return scheduledSessions.findById(scheduledSessionId)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "scheduled-session-not-found",
					"Scheduled session not found."));
	}

	/** Strangers get the same {@code 404} as for a missing id. */
	private Role roleFor(User viewer, TrainingPlan plan) {
		return access.roleFor(viewer, plan.getOwner(), "scheduled-session-not-found", "Scheduled session not found.");
	}

	private static void requireScheduled(ScheduledSession scheduled, String detail) {
		if (scheduled.getStatus() != ScheduledStatus.SCHEDULED) {
			throw new ApiException(HttpStatus.CONFLICT, "session-not-scheduled", detail);
		}
	}

}
