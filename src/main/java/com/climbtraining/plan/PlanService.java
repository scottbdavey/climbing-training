package com.climbtraining.plan;

import com.climbtraining.common.error.ApiException;
import com.climbtraining.common.error.StaleVersion;
import com.climbtraining.common.web.PageResponse;
import com.climbtraining.goal.Goal;
import com.climbtraining.goal.GoalRepository;
import com.climbtraining.goal.TrainingEvent;
import com.climbtraining.goal.TrainingEventRepository;
import com.climbtraining.plan.PlanAccess.Role;
import com.climbtraining.plan.PlanResponses.PlanDetail;
import com.climbtraining.plan.PlanResponses.PlanSummary;
import com.climbtraining.reference.Adaptation;
import com.climbtraining.reference.AdaptationRepository;
import com.climbtraining.user.User;
import com.climbtraining.user.UserRepository;
import com.climbtraining.user.UserService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Plans and their phase/week structure (SPEC §4.3). Every structural change bumps the plan's version, so two
 * people editing the same plan's structure at once get {@code 409 stale-version} instead of overlapping weeks.
 */
@Service
public class PlanService {

	private final UserService userService;

	private final UserRepository users;

	private final TrainingPlanRepository plans;

	private final TrainingPhaseRepository phases;

	private final TrainingWeekRepository weeks;

	private final GoalRepository goals;

	private final TrainingEventRepository events;

	private final AdaptationRepository adaptations;

	private final PlanAccess access;

	private final PlanViews views;

	private final EntityManager entityManager;

	public PlanService(UserService userService, UserRepository users, TrainingPlanRepository plans,
			TrainingPhaseRepository phases, TrainingWeekRepository weeks, GoalRepository goals,
			TrainingEventRepository events, AdaptationRepository adaptations, PlanAccess access, PlanViews views,
			EntityManager entityManager) {
		this.userService = userService;
		this.users = users;
		this.plans = plans;
		this.phases = phases;
		this.weeks = weeks;
		this.goals = goals;
		this.events = events;
		this.adaptations = adaptations;
		this.access = access;
		this.views = views;
		this.entityManager = entityManager;
	}

	// Plans -----------------------------------------------------------------------------------------------

	@Transactional(readOnly = true)
	public PageResponse<PlanSummary> list(Long userId, Long athleteId, Pageable pageable) {
		User viewer = userService.getCurrent(userId);
		User athlete = findAthlete(viewer, athleteId);
		return PageResponse.from(plans.findByOwnerIdOrderByCreatedAtDesc(athlete.getId(), pageable),
				PlanSummary::from);
	}

	/** The athlete creates plans for themselves; an active coach creates them for a client. */
	@Transactional
	public PlanDetail create(Long userId, Long athleteId, PlanRequests.CreatePlan request) {
		User viewer = userService.getCurrent(userId);
		User athlete = findAthlete(viewer, athleteId);
		TrainingPlan plan = new TrainingPlan(athlete, viewer, request.name().trim());
		plan.setDescription(blankToNull(request.description()));
		plan.setGoal(request.goalId() == null ? null : findGoal(athlete, request.goalId()));
		plan.setEvent(request.eventId() == null ? null : findEvent(athlete, request.eventId()));
		if (request.status() != null) {
			plan.setStatus(request.status());
		}
		plans.save(plan);
		return views.plan(plan, viewer, access.roleFor(viewer, plan));
	}

	@Transactional(readOnly = true)
	public PlanDetail get(Long userId, Long planId) {
		User viewer = userService.getCurrent(userId);
		TrainingPlan plan = findPlan(planId);
		return views.plan(plan, viewer, access.roleFor(viewer, plan));
	}

	@Transactional
	public PlanDetail update(Long userId, Long planId, PlanRequests.UpdatePlan request) {
		User viewer = userService.getCurrent(userId);
		TrainingPlan plan = findPlan(planId);
		access.requireStructureEdit(viewer, plan);
		StaleVersion.check(request.version(), plan.getVersion());
		if (request.name() != null) {
			plan.setName(request.name().trim());
		}
		if (request.description() != null) {
			plan.setDescription(blankToNull(request.description().orElse(null)));
		}
		if (request.goalId() != null) {
			plan.setGoal(request.goalId().map(id -> findGoal(plan.getOwner(), id)).orElse(null));
		}
		if (request.eventId() != null) {
			plan.setEvent(request.eventId().map(id -> findEvent(plan.getOwner(), id)).orElse(null));
		}
		if (request.status() != null) {
			plan.setStatus(request.status());
		}
		plans.flush();
		return views.plan(plan, viewer, access.roleFor(viewer, plan));
	}

	/** Plans with history (locked sessions) can't be deleted; archive them instead. */
	@Transactional
	public void delete(Long userId, Long planId) {
		User viewer = userService.getCurrent(userId);
		TrainingPlan plan = findPlan(planId);
		access.requireStructureEdit(viewer, plan);
		requireNoLockedSessions(plan, plan.weeks(), "Archive the plan instead: it has past or completed sessions.");
		plans.delete(plan);
	}

	// Phases ----------------------------------------------------------------------------------------------

	@Transactional
	public PlanDetail addPhase(Long userId, Long planId, PlanRequests.CreatePhase request) {
		User viewer = userService.getCurrent(userId);
		TrainingPlan plan = lockForStructureEdit(viewer, findPlan(planId));
		TrainingPhase phase = plan.addPhase(request.type(), request.name().trim());
		phase.setNotes(blankToNull(request.notes()));
		if (request.focusAdaptations() != null) {
			phase.replaceFocusAdaptations(resolveAdaptations(request.focusAdaptations()));
		}
		plans.flush();
		return views.plan(plan, viewer, access.roleFor(viewer, plan));
	}

	@Transactional
	public PlanDetail updatePhase(Long userId, Long phaseId, PlanRequests.UpdatePhase request) {
		User viewer = userService.getCurrent(userId);
		TrainingPhase phase = findPhase(phaseId);
		TrainingPlan plan = lockForStructureEdit(viewer, phase.getPlan());
		if (request.type() != null) {
			phase.setType(request.type());
		}
		if (request.name() != null) {
			phase.setName(request.name().trim());
		}
		if (request.notes() != null) {
			phase.setNotes(blankToNull(request.notes().orElse(null)));
		}
		if (request.focusAdaptations() != null) {
			phase.replaceFocusAdaptations(resolveAdaptations(request.focusAdaptations()));
		}
		return views.plan(plan, viewer, access.roleFor(viewer, plan));
	}

	@Transactional
	public PlanDetail reorderPhase(Long userId, Long phaseId, int position) {
		User viewer = userService.getCurrent(userId);
		TrainingPhase phase = findPhase(phaseId);
		TrainingPlan plan = lockForStructureEdit(viewer, phase.getPlan());
		plan.movePhase(phase, position);
		return views.plan(plan, viewer, access.roleFor(viewer, plan));
	}

	@Transactional
	public PlanDetail deletePhase(Long userId, Long phaseId) {
		User viewer = userService.getCurrent(userId);
		TrainingPhase phase = findPhase(phaseId);
		TrainingPlan plan = lockForStructureEdit(viewer, phase.getPlan());
		requireNoLockedSessions(plan, phase.getWeeks(), "This phase has past or completed sessions.");
		plan.removePhase(phase);
		plans.flush();
		return views.plan(plan, viewer, access.roleFor(viewer, plan));
	}

	// Weeks -----------------------------------------------------------------------------------------------

	@Transactional
	public PlanDetail addWeek(Long userId, Long phaseId, PlanRequests.CreateWeek request) {
		User viewer = userService.getCurrent(userId);
		TrainingPhase phase = findPhase(phaseId);
		TrainingPlan plan = lockForStructureEdit(viewer, phase.getPlan());
		requireNoOverlap(plan, request.startDate(), null);
		TrainingWeek week = phase.addWeek(request.startDate());
		week.setIntent(blankToNull(request.intent()));
		week.setNotes(blankToNull(request.notes()));
		plans.flush();
		return views.plan(plan, viewer, access.roleFor(viewer, plan));
	}

	/** A week's start date can only change while it has no sessions, as their dates derive from it. */
	@Transactional
	public PlanDetail updateWeek(Long userId, Long weekId, PlanRequests.UpdateWeek request) {
		User viewer = userService.getCurrent(userId);
		TrainingWeek week = findWeek(weekId);
		TrainingPlan plan = lockForStructureEdit(viewer, week.getPhase().getPlan());
		if (request.startDate() != null && !request.startDate().equals(week.getStartDate())) {
			if (!week.getSessions().isEmpty()) {
				throw new ApiException(HttpStatus.CONFLICT, "week-has-sessions",
						"Move or remove this week's sessions before changing its start date.");
			}
			requireNoOverlap(plan, request.startDate(), week);
			week.setStartDate(request.startDate());
		}
		if (request.intent() != null) {
			week.setIntent(blankToNull(request.intent().orElse(null)));
		}
		if (request.notes() != null) {
			week.setNotes(blankToNull(request.notes().orElse(null)));
		}
		return views.plan(plan, viewer, access.roleFor(viewer, plan));
	}

	@Transactional
	public PlanDetail deleteWeek(Long userId, Long weekId) {
		User viewer = userService.getCurrent(userId);
		TrainingWeek week = findWeek(weekId);
		TrainingPlan plan = lockForStructureEdit(viewer, week.getPhase().getPlan());
		requireNoLockedSessions(plan, List.of(week), "This week has past or completed sessions.");
		week.getPhase().removeWeek(week);
		plans.flush();
		return views.plan(plan, viewer, access.roleFor(viewer, plan));
	}

	// Helpers ---------------------------------------------------------------------------------------------

	private TrainingPlan lockForStructureEdit(User viewer, TrainingPlan plan) {
		access.requireStructureEdit(viewer, plan);
		// Locks the row and bumps the version now (not at commit), so the response carries the new version.
		entityManager.lock(plan, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
		return plan;
	}

	private User findAthlete(User viewer, Long athleteId) {
		User athlete = users.findById(athleteId)
			.filter(User::isActive)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "athlete-not-found", "Athlete not found."));
		access.roleFor(viewer, athlete, "athlete-not-found", "Athlete not found.");
		return athlete;
	}

	private TrainingPlan findPlan(Long planId) {
		return plans.findById(planId)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "plan-not-found", "Plan not found."));
	}

	private TrainingPhase findPhase(Long phaseId) {
		return phases.findById(phaseId)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "phase-not-found", "Phase not found."));
	}

	private TrainingWeek findWeek(Long weekId) {
		return weeks.findById(weekId)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "week-not-found", "Week not found."));
	}

	/** Goals and events must be the athlete's own; anything else reads as unknown. */
	private Goal findGoal(User athlete, Long goalId) {
		return goals.findByIdAndUserId(goalId, athlete.getId())
			.orElseThrow(() -> unprocessable("unknown-goal", "Goal " + goalId + " does not exist."));
	}

	private TrainingEvent findEvent(User athlete, Long eventId) {
		return events.findByIdAndUserId(eventId, athlete.getId())
			.orElseThrow(() -> unprocessable("unknown-event", "Event " + eventId + " does not exist."));
	}

	private static void requireNoOverlap(TrainingPlan plan, LocalDate startDate, TrainingWeek except) {
		for (TrainingWeek existing : plan.weeks()) {
			if (existing != except && existing.overlaps(startDate)) {
				throw unprocessable("week-overlap", "Weeks in a plan cannot overlap; week starting "
						+ existing.getStartDate() + " already covers part of that range.");
			}
		}
	}

	private void requireNoLockedSessions(TrainingPlan plan, Collection<TrainingWeek> scope, String detail) {
		LocalDate today = access.athleteToday(plan);
		boolean locked = scope.stream()
			.flatMap(week -> week.getSessions().stream())
			.anyMatch(session -> session.isLocked(today));
		if (locked) {
			throw new ApiException(HttpStatus.CONFLICT, "contains-locked-sessions", detail);
		}
	}

	private List<PhaseAdaptation> resolveAdaptations(List<PlanRequests.AdaptationTarget> targets) {
		Set<String> codes = new HashSet<>();
		for (PlanRequests.AdaptationTarget target : targets) {
			if (!codes.add(target.code())) {
				throw unprocessable("duplicate-adaptation", "'" + target.code() + "' is listed more than once.");
			}
		}
		Map<String, Adaptation> byCode = adaptations.findByCodeIn(codes)
			.stream()
			.collect(Collectors.toMap(Adaptation::getCode, Function.identity()));
		if (byCode.size() != codes.size()) {
			Set<String> unknown = new TreeSet<>(codes);
			unknown.removeAll(byCode.keySet());
			throw unprocessable("unknown-adaptation", "Unknown adaptation: " + String.join(", ", unknown));
		}
		return targets.stream().map(t -> new PhaseAdaptation(byCode.get(t.code()), t.priority())).toList();
	}

	static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

	static ApiException unprocessable(String type, String detail) {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, type, detail);
	}

}
