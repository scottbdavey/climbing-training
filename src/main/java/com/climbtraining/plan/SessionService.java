package com.climbtraining.plan;

import static com.climbtraining.plan.PlanService.blankToNull;
import static com.climbtraining.plan.PlanService.unprocessable;

import com.climbtraining.common.error.ApiException;
import com.climbtraining.common.error.StaleVersion;
import com.climbtraining.exercise.Exercise;
import com.climbtraining.exercise.ExerciseService;
import com.climbtraining.plan.PlanAccess.DetailLevel;
import com.climbtraining.plan.PlanAccess.Role;
import com.climbtraining.plan.PlanResponses.SessionDetail;
import com.climbtraining.reference.Equipment;
import com.climbtraining.reference.Grade;
import com.climbtraining.reference.GradeRepository;
import com.climbtraining.user.User;
import com.climbtraining.user.UserService;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Planned sessions and their prescriptions (SPEC §4.3, §6.1, §6.2). Any active coach of the athlete, or the
 * athlete, can add sessions to any week. Only the author edits a session; the athlete may also cancel it.
 * Sessions dated before the athlete's today are locked.
 */
@Service
public class SessionService {

	private final UserService userService;

	private final TrainingWeekRepository weeks;

	private final PlannedSessionRepository sessions;

	private final ExercisePrescriptionRepository prescriptions;

	private final ExerciseService exerciseService;

	private final GradeRepository grades;

	private final PlanAccess access;

	private final PlanViews views;

	private final ApplicationEventPublisher events;

	public SessionService(UserService userService, TrainingWeekRepository weeks, PlannedSessionRepository sessions,
			ExercisePrescriptionRepository prescriptions, ExerciseService exerciseService, GradeRepository grades,
			PlanAccess access, PlanViews views, ApplicationEventPublisher events) {
		this.userService = userService;
		this.weeks = weeks;
		this.sessions = sessions;
		this.prescriptions = prescriptions;
		this.exerciseService = exerciseService;
		this.grades = grades;
		this.access = access;
		this.views = views;
		this.events = events;
	}

	// Sessions --------------------------------------------------------------------------------------------

	@Transactional
	public SessionDetail create(Long userId, Long weekId, PlanRequests.CreateSession request) {
		User viewer = userService.getCurrent(userId);
		TrainingWeek week = weeks.findById(weekId)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "week-not-found", "Week not found."));
		TrainingPlan plan = week.getPhase().getPlan();
		Role role = access.roleFor(viewer, plan);
		LocalDate date = week.getStartDate().plusDays(request.dayOffset());
		if (date.isBefore(access.athleteToday(plan))) {
			throw unprocessable("date-in-past", "Sessions can't be added on a date that has already passed.");
		}
		PlannedSession session = new PlannedSession(week, viewer, request.title().trim(), request.sessionType(),
				request.dayOffset());
		session.setEstimatedDurationMin(request.estimatedDurationMin());
		session.setIntensity(request.intensity());
		session.setCoachNotes(blankToNull(request.coachNotes()));
		session.schedule(plan.getOwner(), request.scheduledTime());
		week.addSession(session);
		sessions.saveAndFlush(session);
		if (!session.isAuthoredBy(plan.getOwner())) {
			events.publishEvent(new SessionEvents.SessionAdded(session.getId(), plan.getOwner().getId(), viewer.getId()));
		}
		return views.session(session, viewer, role);
	}

	/** Other coaches' sessions come back as busy blocks without title, notes or prescriptions. */
	@Transactional(readOnly = true)
	public SessionDetail get(Long userId, Long sessionId) {
		User viewer = userService.getCurrent(userId);
		PlannedSession session = findSession(sessionId);
		return views.session(session, viewer, access.roleFor(viewer, plan(session)));
	}

	@Transactional
	public SessionDetail update(Long userId, Long sessionId, PlanRequests.UpdateSession request) {
		User viewer = userService.getCurrent(userId);
		PlannedSession session = findEditable(viewer, sessionId);
		StaleVersion.check(request.version(), session.getVersion());
		if (request.title() != null) {
			session.setTitle(request.title().trim());
		}
		if (request.sessionType() != null) {
			session.setSessionType(request.sessionType());
		}
		if (request.estimatedDurationMin() != null) {
			session.setEstimatedDurationMin(request.estimatedDurationMin().orElse(null));
		}
		if (request.intensity() != null) {
			session.setIntensity(request.intensity().orElse(null));
		}
		if (request.coachNotes() != null) {
			session.setCoachNotes(blankToNull(request.coachNotes().orElse(null)));
		}
		sessions.flush();
		return views.session(session, viewer, roleOf(viewer, session));
	}

	/** Cancels rather than deletes so history and the original author remain (SPEC §4.3). */
	@Transactional
	public void cancel(Long userId, Long sessionId) {
		User viewer = userService.getCurrent(userId);
		PlannedSession session = findSession(sessionId);
		TrainingPlan plan = plan(session);
		Role role = access.roleFor(viewer, plan);
		boolean author = session.isAuthoredBy(viewer);
		if (!author && role != Role.ATHLETE) {
			throw forbiddenNotAuthor();
		}
		access.requireChangeable(session, plan);
		session.cancel(author ? CancelReason.DELETED_BY_AUTHOR : CancelReason.CANCELLED_BY_ATHLETE);
	}

	/**
	 * Called when a coaching relationship ends (SPEC §6.3): the coach's sessions from the athlete's today
	 * onwards are cancelled unless locked. Returns how many were cancelled.
	 */
	@Transactional
	public int cancelFutureSessionsOf(User coach, User athlete, LocalDate athleteToday) {
		int cancelled = 0;
		for (PlannedSession session : sessions.findActiveFromDate(coach.getId(), athlete.getId(), athleteToday)) {
			if (!session.isLocked(athleteToday)) {
				session.cancel(CancelReason.COACH_REMOVED);
				cancelled++;
			}
		}
		return cancelled;
	}

	// Prescriptions ---------------------------------------------------------------------------------------

	@Transactional
	public SessionDetail addPrescription(Long userId, Long sessionId, PlanRequests.CreatePrescription request) {
		User viewer = userService.getCurrent(userId);
		PlannedSession session = findEditable(viewer, sessionId);
		Exercise exercise = exerciseService.findUsable(request.exerciseId(), viewer);
		ExercisePrescription prescription = new ExercisePrescription(session, exercise,
				session.getPrescriptions().size() + 1);
		prescription.setImplement(resolveImplement(exercise, request.implement()));
		prescription.setNotes(blankToNull(request.notes()));
		prescription.setSetCount(request.sets());
		prescription.setDefaults(PlanRequests.DoseRequest.toDose(request.defaults()));
		prescription.setRestBetweenRepsSeconds(request.restBetweenRepsSeconds());
		prescription.setRestBetweenSetsSeconds(request.restBetweenSetsSeconds());
		prescription.setTargetGrade(request.targetGradeId() == null ? null : findGrade(request.targetGradeId()));
		if (request.sets() != null) {
			prescription.replaceSets(Collections.nCopies(request.sets(),
					new ExercisePrescription.SetSpec(prescription.getDefaults(), request.restBetweenSetsSeconds())));
		}
		session.addPrescription(prescription);
		sessions.flush();
		return views.session(session, viewer, roleOf(viewer, session));
	}

	@Transactional
	public SessionDetail updatePrescription(Long userId, Long prescriptionId,
			PlanRequests.UpdatePrescription request) {
		User viewer = userService.getCurrent(userId);
		ExercisePrescription prescription = findEditablePrescription(viewer, prescriptionId);
		if (request.implement() != null) {
			prescription.setImplement(resolveImplement(prescription.getExercise(), request.implement().orElse(null)));
		}
		if (request.notes() != null) {
			prescription.setNotes(blankToNull(request.notes().orElse(null)));
		}
		if (request.defaults() != null) {
			prescription.setDefaults(request.defaults().toDose());
		}
		if (request.restBetweenRepsSeconds() != null) {
			prescription.setRestBetweenRepsSeconds(request.restBetweenRepsSeconds().orElse(null));
		}
		if (request.restBetweenSetsSeconds() != null) {
			prescription.setRestBetweenSetsSeconds(request.restBetweenSetsSeconds().orElse(null));
		}
		if (request.targetGradeId() != null) {
			prescription.setTargetGrade(request.targetGradeId().map(this::findGrade).orElse(null));
		}
		return views.session(prescription.getSession(), viewer, roleOf(viewer, prescription.getSession()));
	}

	@Transactional
	public SessionDetail replaceSets(Long userId, Long prescriptionId, List<PlanRequests.SetRequest> request) {
		User viewer = userService.getCurrent(userId);
		ExercisePrescription prescription = findEditablePrescription(viewer, prescriptionId);
		prescription.replaceSets(request.stream()
			.map(set -> new ExercisePrescription.SetSpec(set.dose().toDose(), set.restAfterSeconds()))
			.toList());
		prescription.setSetCount(request.size());
		sessions.flush();
		return views.session(prescription.getSession(), viewer, roleOf(viewer, prescription.getSession()));
	}

	@Transactional
	public SessionDetail deletePrescription(Long userId, Long prescriptionId) {
		User viewer = userService.getCurrent(userId);
		ExercisePrescription prescription = findEditablePrescription(viewer, prescriptionId);
		PlannedSession session = prescription.getSession();
		session.removePrescription(prescription);
		sessions.flush();
		return views.session(session, viewer, roleOf(viewer, session));
	}

	// Helpers ---------------------------------------------------------------------------------------------

	private PlannedSession findSession(Long sessionId) {
		return sessions.findById(sessionId)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "session-not-found", "Session not found."));
	}

	/** Visible to the viewer, authored by them, and not locked or cancelled. */
	private PlannedSession findEditable(User viewer, Long sessionId) {
		PlannedSession session = findSession(sessionId);
		TrainingPlan plan = plan(session);
		access.roleFor(viewer, plan);
		if (!session.isAuthoredBy(viewer)) {
			throw forbiddenNotAuthor();
		}
		access.requireChangeable(session, plan);
		return session;
	}

	private ExercisePrescription findEditablePrescription(User viewer, Long prescriptionId) {
		ExercisePrescription prescription = prescriptions.findById(prescriptionId)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "prescription-not-found",
					"Prescription not found."));
		PlannedSession session = prescription.getSession();
		Role role = access.roleFor(viewer, plan(session));
		if (access.detailLevel(viewer, role, session) == DetailLevel.BUSY_BLOCK) {
			// Another coach's prescription: they can't see it, so it doesn't exist for them.
			throw new ApiException(HttpStatus.NOT_FOUND, "prescription-not-found", "Prescription not found.");
		}
		findEditable(viewer, session.getId());
		return prescription;
	}

	/** The implement must be one of the exercise's alternative equipment (SPEC §4.3, kit variants). */
	private static Equipment resolveImplement(Exercise exercise, String code) {
		if (code == null || code.isBlank()) {
			return null;
		}
		return exercise.findEquipment(code.trim())
			.orElseThrow(() -> unprocessable("implement-not-allowed",
					"'" + code + "' is not equipment this exercise can be done with."));
	}

	private Grade findGrade(Long gradeId) {
		return grades.findWithSystemById(gradeId)
			.orElseThrow(() -> unprocessable("unknown-grade", "Grade " + gradeId + " does not exist."));
	}

	private Role roleOf(User viewer, PlannedSession session) {
		return access.roleFor(viewer, plan(session));
	}

	private static TrainingPlan plan(PlannedSession session) {
		return session.getWeek().getPhase().getPlan();
	}

	static ApiException forbiddenNotAuthor() {
		return new ApiException(HttpStatus.FORBIDDEN, "not-session-author",
				"Only the session's author can change it.");
	}

}
