package com.climbtraining.actual;

import com.climbtraining.actual.ActualResponses.ActualSessionDetail;
import com.climbtraining.actual.ActualResponses.ActualSessionSummary;
import com.climbtraining.actual.ActualResponses.ComplianceResponse;
import com.climbtraining.actual.ActualResponses.PrescriptionCompliance;
import com.climbtraining.actual.ActualResponses.SetCompliance;
import com.climbtraining.actual.ActualResponses.SuggestedLink;
import com.climbtraining.common.error.ApiException;
import com.climbtraining.common.error.StaleVersion;
import com.climbtraining.common.web.PageResponse;
import com.climbtraining.exercise.Exercise;
import com.climbtraining.exercise.ExerciseService;
import com.climbtraining.gym.GymService;
import com.climbtraining.plan.ExercisePrescription;
import com.climbtraining.plan.ExercisePrescriptionRepository;
import com.climbtraining.plan.PlanAccess;
import com.climbtraining.plan.PlanAccess.Role;
import com.climbtraining.plan.PlanResponses.ExerciseRef;
import com.climbtraining.plan.PlanResponses.UserRef;
import com.climbtraining.plan.PlannedSession;
import com.climbtraining.plan.PrescriptionSet;
import com.climbtraining.plan.ScheduledSession;
import com.climbtraining.plan.ScheduledSessionRepository;
import com.climbtraining.plan.TrainingPlan;
import com.climbtraining.reference.Equipment;
import com.climbtraining.user.Timezones;
import com.climbtraining.user.User;
import com.climbtraining.user.UserRepository;
import com.climbtraining.user.UserService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Logging what actually happened, linking it to scheduled sessions and comparing it with the prescription
 * (SPEC §4.5, §6.4). Only the athlete writes. Linking marks a scheduled session COMPLETED or PARTIAL, which
 * locks it; unlinking puts it back to SCHEDULED.
 */
@Service
public class ActualService {

	private static final LocalDate EARLIEST = LocalDate.of(1900, 1, 1);

	private static final LocalDate LATEST = LocalDate.of(9999, 12, 31);

	private final UserService userService;

	private final UserRepository users;

	private final ActualSessionRepository actuals;

	private final ActualSessionLinkRepository links;

	private final ActualExerciseRepository actualExercises;

	private final ScheduledSessionRepository scheduledSessions;

	private final ExercisePrescriptionRepository prescriptions;

	private final ExerciseService exerciseService;

	private final PlanAccess access;

	private final ActualViews views;

	private final Clock clock;

	private final ApplicationEventPublisher events;

	private final GymService gyms;

	public ActualService(UserService userService, UserRepository users, ActualSessionRepository actuals,
			ActualSessionLinkRepository links, ActualExerciseRepository actualExercises,
			ScheduledSessionRepository scheduledSessions, ExercisePrescriptionRepository prescriptions,
			ExerciseService exerciseService, PlanAccess access, ActualViews views, Clock clock,
			ApplicationEventPublisher events, GymService gyms) {
		this.userService = userService;
		this.users = users;
		this.actuals = actuals;
		this.links = links;
		this.actualExercises = actualExercises;
		this.scheduledSessions = scheduledSessions;
		this.prescriptions = prescriptions;
		this.exerciseService = exerciseService;
		this.access = access;
		this.views = views;
		this.clock = clock;
		this.events = events;
		this.gyms = gyms;
	}

	// Actual sessions -------------------------------------------------------------------------------------

	@Transactional(readOnly = true)
	public PageResponse<ActualSessionSummary> list(Long userId, Long athleteId, LocalDate from, LocalDate to,
			Pageable pageable) {
		User viewer = userService.getCurrent(userId);
		User athlete = findAthlete(viewer, athleteId);
		Role role = access.roleFor(viewer, athlete, "athlete-not-found", "Athlete not found.");
		return PageResponse.from(actuals.findForAthlete(athlete.getId(), from == null ? EARLIEST : from,
				to == null ? LATEST : to, pageable), actual -> views.summary(actual, viewer, role));
	}

	@Transactional
	public ActualSessionDetail create(Long userId, Long athleteId, ActualRequests.CreateActualSession request) {
		User viewer = userService.getCurrent(userId);
		User athlete = findAthlete(viewer, athleteId);
		requireAthlete(access.roleFor(viewer, athlete, "athlete-not-found", "Athlete not found."));
		String timezone = request.timezone() == null ? athlete.getTimezone()
				: Timezones.requireValid(request.timezone());
		requireValidTiming(request.startedAt(), request.endedAt());
		ActualSession actual = new ActualSession(athlete, request.startedAt(), request.endedAt(), timezone,
				request.locationType());
		actual.setLocationText(blankToNull(request.locationText()));
		actual.setGym(request.gymId() == null ? null : gyms.findCurrent(request.gymId()));
		actual.setSessionRpe(request.sessionRpe());
		actual.setFelt(request.felt());
		actual.setNotes(blankToNull(request.notes()));
		actuals.saveAndFlush(actual);
		return views.detail(actual, viewer, Role.ATHLETE);
	}

	@Transactional(readOnly = true)
	public ActualSessionDetail get(Long userId, Long actualId) {
		User viewer = userService.getCurrent(userId);
		ActualSession actual = findActual(actualId);
		return views.detail(actual, viewer, roleFor(viewer, actual));
	}

	@Transactional
	public ActualSessionDetail update(Long userId, Long actualId, ActualRequests.UpdateActualSession request) {
		User viewer = userService.getCurrent(userId);
		ActualSession actual = findWritable(viewer, actualId);
		StaleVersion.check(request.version(), actual.getVersion());
		Instant startedAt = request.startedAt() != null ? request.startedAt() : actual.getStartedAt();
		Instant endedAt = request.endedAt() != null ? request.endedAt().orElse(null) : actual.getEndedAt();
		String timezone = request.timezone() != null ? Timezones.requireValid(request.timezone())
				: actual.getTimezone();
		requireValidTiming(startedAt, endedAt);
		actual.setTiming(startedAt, endedAt, timezone);
		if (request.locationType() != null) {
			actual.setLocationType(request.locationType());
		}
		if (request.locationText() != null) {
			actual.setLocationText(blankToNull(request.locationText().orElse(null)));
		}
		if (request.gymId() != null) {
			actual.setGym(request.gymId().map(gyms::findCurrent).orElse(null));
		}
		if (request.sessionRpe() != null) {
			actual.setSessionRpe(request.sessionRpe().orElse(null));
		}
		if (request.felt() != null) {
			actual.setFelt(request.felt().orElse(null));
		}
		if (request.notes() != null) {
			actual.setNotes(blankToNull(request.notes().orElse(null)));
		}
		actuals.flush();
		return views.detail(actual, viewer, Role.ATHLETE);
	}

	/** Linked sessions go back to SCHEDULED, which unlocks those still in the future. */
	@Transactional
	public void delete(Long userId, Long actualId) {
		User viewer = userService.getCurrent(userId);
		ActualSession actual = findWritable(viewer, actualId);
		actual.getLinks().forEach(link -> link.getScheduledSession().markUnlinked());
		actuals.delete(actual);
	}

	// Links -----------------------------------------------------------------------------------------------

	/**
	 * Unlinked scheduled sessions on the same local date, then (ranked lower) a day either side within the same
	 * plan week (SPEC §6.4).
	 */
	@Transactional(readOnly = true)
	public List<SuggestedLink> suggestedLinks(Long userId, Long actualId) {
		User viewer = userService.getCurrent(userId);
		ActualSession actual = findWritable(viewer, actualId);
		LocalDate date = actual.getLocalDate();
		return scheduledSessions.findLinkCandidates(actual.getAthlete().getId(), date.minusDays(1), date.plusDays(1))
			.stream()
			.filter(scheduled -> scheduled.getScheduledDate().equals(date)
					|| scheduled.getPlannedSession().getWeek().contains(date))
			.map(scheduled -> suggestion(scheduled, actual))
			.sorted(Comparator.comparing(SuggestedLink::sameDay)
				.thenComparingDouble(SuggestedLink::exerciseMatch)
				.reversed()
				.thenComparing(SuggestedLink::date)
				.thenComparing(SuggestedLink::scheduledSessionId))
			.toList();
	}

	@Transactional
	public ActualSessionDetail link(Long userId, Long actualId, ActualRequests.CreateLink request) {
		User viewer = userService.getCurrent(userId);
		ActualSession actual = findWritable(viewer, actualId);
		ScheduledSession scheduled = scheduledSessions.findById(request.scheduledSessionId())
			.filter(s -> Objects.equals(s.getAthlete().getId(), actual.getAthlete().getId()))
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "scheduled-session-not-found",
					"Scheduled session not found."));
		if (!scheduled.getPlannedSession().isActive()) {
			throw new ApiException(HttpStatus.CONFLICT, "session-cancelled", "This session has been cancelled.");
		}
		if (scheduled.isLinked() || links.findByScheduledSessionId(scheduled.getId()).isPresent()) {
			throw new ApiException(HttpStatus.CONFLICT, "already-linked",
					"This session is already linked to an actual session.");
		}
		actual.link(scheduled, clock.instant());
		Compliance.refresh(actual);
		actuals.flush();
		User author = scheduled.getPlannedSession().getAuthor();
		if (author != null && !Objects.equals(author.getId(), actual.getAthlete().getId())) {
			events.publishEvent(new SessionCompletedEvent(scheduled.getId(), actual.getId(),
					actual.getAthlete().getId(), author.getId()));
		}
		return views.detail(actual, viewer, Role.ATHLETE);
	}

	/** Exercises logged against the session's prescriptions keep their values but lose the link. */
	@Transactional
	public ActualSessionDetail unlink(Long userId, Long actualId, Long scheduledSessionId) {
		User viewer = userService.getCurrent(userId);
		ActualSession actual = findWritable(viewer, actualId);
		ActualSessionLink link = actual.findLink(scheduledSessionId)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "link-not-found",
					"That session isn't linked to this actual session."));
		ScheduledSession scheduled = link.getScheduledSession();
		actual.getExercises().forEach(exercise -> exercise.detachFrom(scheduled.getPlannedSession()));
		actual.unlink(link);
		scheduled.markUnlinked();
		Compliance.refresh(actual);
		actuals.flush();
		return views.detail(actual, viewer, Role.ATHLETE);
	}

	// Exercises and sets ----------------------------------------------------------------------------------

	@Transactional
	public ActualSessionDetail addExercise(Long userId, Long actualId, ActualRequests.CreateActualExercise request) {
		User viewer = userService.getCurrent(userId);
		ActualSession actual = findWritable(viewer, actualId);
		Exercise exercise = exerciseService.findUsable(request.exerciseId(), viewer);
		ExercisePrescription prescription = request.prescriptionId() == null ? null
				: findLinkedPrescription(actual, request.prescriptionId());
		ActualExercise logged = new ActualExercise(actual, exercise, actual.getExercises().size() + 1, prescription);
		logged.setImplement(resolveImplement(exercise, request.implement()));
		logged.setNotes(blankToNull(request.notes()));
		if (request.sets() != null) {
			logged.replaceSets(setSpecs(prescription, request.sets()));
		}
		actual.addExercise(logged);
		Compliance.refresh(actual);
		actuals.flush();
		return views.detail(actual, viewer, Role.ATHLETE);
	}

	@Transactional
	public ActualSessionDetail updateExercise(Long userId, Long actualExerciseId,
			ActualRequests.UpdateActualExercise request) {
		User viewer = userService.getCurrent(userId);
		ActualExercise logged = findWritableExercise(viewer, actualExerciseId);
		if (request.implement() != null) {
			logged.setImplement(resolveImplement(logged.getExercise(), request.implement().orElse(null)));
		}
		if (request.notes() != null) {
			logged.setNotes(blankToNull(request.notes().orElse(null)));
		}
		actuals.flush();
		return views.detail(logged.getActualSession(), viewer, Role.ATHLETE);
	}

	@Transactional
	public ActualSessionDetail deleteExercise(Long userId, Long actualExerciseId) {
		User viewer = userService.getCurrent(userId);
		ActualExercise logged = findWritableExercise(viewer, actualExerciseId);
		ActualSession actual = logged.getActualSession();
		actual.removeExercise(logged);
		Compliance.refresh(actual);
		actuals.flush();
		return views.detail(actual, viewer, Role.ATHLETE);
	}

	@Transactional
	public ActualSessionDetail replaceSets(Long userId, Long actualExerciseId,
			List<ActualRequests.ActualSetRequest> request) {
		User viewer = userService.getCurrent(userId);
		ActualExercise logged = findWritableExercise(viewer, actualExerciseId);
		logged.replaceSets(setSpecs(logged.getPrescription(), request));
		ActualSession actual = logged.getActualSession();
		Compliance.refresh(actual);
		actuals.flush();
		return views.detail(actual, viewer, Role.ATHLETE);
	}

	// Compliance ------------------------------------------------------------------------------------------

	/** The athlete, and coaches who can see the session in full; others get {@code 404}. */
	@Transactional(readOnly = true)
	public ComplianceResponse compliance(Long userId, Long scheduledSessionId) {
		User viewer = userService.getCurrent(userId);
		ScheduledSession scheduled = scheduledSessions.findById(scheduledSessionId)
			.orElseThrow(ActualService::scheduledNotFound);
		PlannedSession planned = scheduled.getPlannedSession();
		TrainingPlan plan = planned.getWeek().getPhase().getPlan();
		Role role = access.roleFor(viewer, plan.getOwner(), "scheduled-session-not-found",
				"Scheduled session not found.");
		if (access.detailLevel(viewer, role, planned) != PlanAccess.DetailLevel.FULL) {
			throw scheduledNotFound();
		}
		Optional<ActualSession> actual = links.findByScheduledSessionId(scheduled.getId())
			.map(ActualSessionLink::getActualSession);
		List<ActualExercise> logged = actual.map(a -> Compliance.exercisesFor(planned, a)).orElse(List.of());

		int prescribed = 0;
		int matched = 0;
		int extra = 0;
		List<PrescriptionCompliance> result = new ArrayList<>();
		for (ExercisePrescription prescription : planned.getPrescriptions()) {
			List<ActualExercise> fulfilling = logged.stream()
				.filter(e -> Objects.equals(e.getPrescription().getId(), prescription.getId()))
				.toList();
			Map<Long, ActualSet> bySetId = new HashMap<>();
			List<ActualSet> extras = new ArrayList<>();
			for (ActualExercise e : fulfilling) {
				for (ActualSet set : e.getSets()) {
					if (set.getPrescriptionSet() == null) {
						extras.add(set);
					}
					else {
						bySetId.putIfAbsent(set.getPrescriptionSet().getId(), set);
					}
				}
			}
			List<SetCompliance> sets = new ArrayList<>();
			for (PrescriptionSet set : prescription.getSets()) {
				ActualSet done = bySetId.get(set.getId());
				sets.add(new SetCompliance(set.getId(), set.getSetNumber(), set.getDose(), set.getRestAfterSeconds(),
						done == null ? null : ActualViews.set(done)));
				prescribed++;
				matched += done == null ? 0 : 1;
			}
			extra += extras.size();
			List<ExerciseRef> substitutes = fulfilling.stream()
				.filter(e -> e.getSubstitutedFor() != null)
				.map(e -> ActualViews.ref(e.getExercise()))
				.distinct()
				.toList();
			result.add(new PrescriptionCompliance(prescription.getId(), ActualViews.ref(prescription.getExercise()),
					substitutes, sets, extras.stream().map(ActualViews::set).toList()));
		}
		return new ComplianceResponse(scheduled.getId(), planned.getId(), scheduled.getStatus(),
				actual.map(ActualSession::getId).orElse(null), prescribed, matched, prescribed - matched, extra,
				result);
	}

	// Helpers ---------------------------------------------------------------------------------------------

	private User findAthlete(User viewer, Long athleteId) {
		User athlete = users.findById(athleteId)
			.filter(User::isActive)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "athlete-not-found", "Athlete not found."));
		access.roleFor(viewer, athlete, "athlete-not-found", "Athlete not found.");
		return athlete;
	}

	private ActualSession findActual(Long actualId) {
		return actuals.findById(actualId)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "actual-session-not-found",
					"Actual session not found."));
	}

	private Role roleFor(User viewer, ActualSession actual) {
		return access.roleFor(viewer, actual.getAthlete(), "actual-session-not-found", "Actual session not found.");
	}

	/** Visible to the viewer and theirs to change: only the athlete logs (SPEC §6.1). */
	ActualSession findWritable(User viewer, Long actualId) {
		ActualSession actual = findActual(actualId);
		requireAthlete(roleFor(viewer, actual));
		return actual;
	}

	private ActualExercise findWritableExercise(User viewer, Long actualExerciseId) {
		ActualExercise logged = actualExercises.findById(actualExerciseId)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "actual-exercise-not-found",
					"Actual exercise not found."));
		Role role = access.roleFor(viewer, logged.getActualSession().getAthlete(), "actual-exercise-not-found",
				"Actual exercise not found.");
		requireAthlete(role);
		return logged;
	}

	static void requireAthlete(Role role) {
		if (role != Role.ATHLETE) {
			throw new ApiException(HttpStatus.FORBIDDEN, "actuals-athlete-only",
					"Only the athlete can log and link their sessions.");
		}
	}

	private void requireValidTiming(Instant startedAt, Instant endedAt) {
		if (startedAt.isAfter(clock.instant())) {
			throw unprocessable("started-in-future", "Sessions can only be logged once they have started.");
		}
		if (endedAt != null && !endedAt.isAfter(startedAt)) {
			throw unprocessable("invalid-times", "endedAt must be after startedAt.");
		}
	}

	/** The prescription must belong to a session already linked to this actual session. */
	private ExercisePrescription findLinkedPrescription(ActualSession actual, Long prescriptionId) {
		Set<Long> linkedSessions = new HashSet<>();
		actual.getLinks().forEach(link -> linkedSessions.add(link.getScheduledSession().getPlannedSession().getId()));
		return prescriptions.findById(prescriptionId)
			.filter(p -> linkedSessions.contains(p.getSession().getId()))
			.orElseThrow(() -> unprocessable("prescription-not-linked",
					"Prescription " + prescriptionId + " isn't part of a session linked to this actual session."));
	}

	/** Each set may fulfil one prescribed set of the exercise's own prescription, once. */
	private static List<ActualExercise.SetSpec> setSpecs(ExercisePrescription prescription,
			List<ActualRequests.ActualSetRequest> requests) {
		Map<Long, PrescriptionSet> prescribed = new HashMap<>();
		if (prescription != null) {
			prescription.getSets().forEach(set -> prescribed.put(set.getId(), set));
		}
		Set<Long> used = new HashSet<>();
		List<ActualExercise.SetSpec> specs = new ArrayList<>();
		for (ActualRequests.ActualSetRequest request : requests) {
			PrescriptionSet target = null;
			if (request.prescriptionSetId() != null) {
				if (prescription == null) {
					throw unprocessable("prescription-set-not-linked",
							"Sets can only match prescribed sets when the exercise fulfils a prescription.");
				}
				target = prescribed.get(request.prescriptionSetId());
				if (target == null) {
					throw unprocessable("unknown-prescription-set", "Prescribed set " + request.prescriptionSetId()
							+ " doesn't belong to this exercise's prescription.");
				}
				if (!used.add(target.getId())) {
					throw unprocessable("duplicate-prescription-set",
							"Prescribed set " + target.getId() + " is matched more than once.");
				}
			}
			specs.add(new ActualExercise.SetSpec(request.performance().toPerformance(), target,
					request.restAfterSeconds(), !Boolean.FALSE.equals(request.completed()),
					blankToNull(request.failureNote())));
		}
		return specs;
	}

	/** Same rule as prescriptions: one of the exercise's alternative equipment (SPEC §4.3, kit variants). */
	private static Equipment resolveImplement(Exercise exercise, String code) {
		if (code == null || code.isBlank()) {
			return null;
		}
		return exercise.findEquipment(code.trim())
			.orElseThrow(() -> unprocessable("implement-not-allowed",
					"'" + code + "' is not equipment this exercise can be done with."));
	}

	private static SuggestedLink suggestion(ScheduledSession scheduled, ActualSession actual) {
		PlannedSession planned = scheduled.getPlannedSession();
		Set<Long> done = new HashSet<>();
		for (ActualExercise e : actual.getExercises()) {
			done.add(e.getExercise().getId());
			if (e.getSubstitutedFor() != null) {
				done.add(e.getSubstitutedFor().getId());
			}
		}
		List<ExercisePrescription> wanted = planned.getPrescriptions();
		long matched = wanted.stream().filter(p -> done.contains(p.getExercise().getId())).count();
		double score = wanted.isEmpty() ? 0 : (double) matched / wanted.size();
		User author = planned.getAuthor();
		return new SuggestedLink(scheduled.getId(), planned.getId(), planned.getTitle(), planned.getSessionType(),
				scheduled.getScheduledDate(),
				author == null ? null : new UserRef(author.getId(), author.getDisplayName()),
				scheduled.getScheduledDate().equals(actual.getLocalDate()), score);
	}

	private static ApiException scheduledNotFound() {
		return new ApiException(HttpStatus.NOT_FOUND, "scheduled-session-not-found", "Scheduled session not found.");
	}

	private static ApiException unprocessable(String type, String detail) {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, type, detail);
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

}
