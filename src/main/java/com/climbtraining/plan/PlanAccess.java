package com.climbtraining.plan;

import com.climbtraining.coaching.PermissionService;
import com.climbtraining.common.error.ApiException;
import com.climbtraining.user.User;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Who may do what with a plan (SPEC §6.1). Users with no relation to the athlete get {@code 404}; coaches
 * who can see a plan but not change it get {@code 403}, since a 404 would mislead them.
 */
@Component
public class PlanAccess {

	public enum Role {

		ATHLETE, COACH

	}

	public enum DetailLevel {

		FULL, BUSY_BLOCK

	}

	private final PermissionService permissions;

	private final Clock clock;

	public PlanAccess(PermissionService permissions, Clock clock) {
		this.permissions = permissions;
		this.clock = clock;
	}

	/** The viewer's role for an athlete's data, or {@code 404} when they have none. */
	public Role roleFor(User viewer, User athlete, String notFoundType, String notFoundDetail) {
		if (viewer.getId().equals(athlete.getId())) {
			return Role.ATHLETE;
		}
		if (athlete.isActive() && permissions.isActiveCoachOf(viewer.getId(), athlete.getId())) {
			return Role.COACH;
		}
		throw new ApiException(HttpStatus.NOT_FOUND, notFoundType, notFoundDetail);
	}

	public Role roleFor(User viewer, TrainingPlan plan) {
		return roleFor(viewer, plan.getOwner(), "plan-not-found", "Plan not found.");
	}

	/** Phase/week structure: the athlete and the plan's creator only. */
	public void requireStructureEdit(User viewer, TrainingPlan plan) {
		if (roleFor(viewer, plan) == Role.COACH && !plan.isCreatedBy(viewer)) {
			throw new ApiException(HttpStatus.FORBIDDEN, "plan-structure-forbidden",
					"Only the athlete and the coach who created this plan can change its structure.");
		}
	}

	public boolean canEditStructure(User viewer, TrainingPlan plan, Role role) {
		return role == Role.ATHLETE || plan.isCreatedBy(viewer);
	}

	/**
	 * Coaches see full details of their own and the athlete's sessions; other coaches' sessions are busy
	 * blocks (date, time, type, intensity, duration).
	 */
	public DetailLevel detailLevel(User viewer, Role role, PlannedSession session) {
		if (role == Role.ATHLETE || session.isAuthoredBy(viewer)
				|| session.isAuthoredBy(session.getWeek().getPhase().getPlan().getOwner())) {
			return DetailLevel.FULL;
		}
		return DetailLevel.BUSY_BLOCK;
	}

	/** Cancelled and locked sessions can't be edited, moved or deleted (SPEC §6.2). */
	public void requireChangeable(PlannedSession session, TrainingPlan plan) {
		if (!session.isActive()) {
			throw new ApiException(HttpStatus.CONFLICT, "session-cancelled", "This session has been cancelled.");
		}
		if (session.isLocked(athleteToday(plan))) {
			throw new ApiException(HttpStatus.CONFLICT, "session-locked",
					"Past or completed sessions can't be changed.");
		}
	}

	/** "Today" for locking is the athlete's local date (SPEC §7.1), never the coach's or the server's. */
	public LocalDate athleteToday(TrainingPlan plan) {
		return athleteToday(plan.getOwner());
	}

	public LocalDate athleteToday(User athlete) {
		return LocalDate.now(clock.withZone(ZoneId.of(athlete.getTimezone())));
	}

}
