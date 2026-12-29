package com.climbtraining.goal;

import com.climbtraining.common.error.ApiException;
import com.climbtraining.common.web.PageResponse;
import com.climbtraining.goal.GoalRequests.AdaptationTarget;
import com.climbtraining.goal.GoalResponses.GoalResponse;
import com.climbtraining.reference.Adaptation;
import com.climbtraining.reference.AdaptationRepository;
import com.climbtraining.reference.Grade;
import com.climbtraining.reference.GradeRepository;
import com.climbtraining.reference.GradeScale;
import com.climbtraining.user.User;
import com.climbtraining.user.UserService;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The athlete's own goals (SPEC §4.2). Goals of other users are reported as {@code 404}. */
@Service
public class GoalService {

	private final UserService userService;

	private final GoalRepository goals;

	private final GradeRepository grades;

	private final AdaptationRepository adaptations;

	public GoalService(UserService userService, GoalRepository goals, GradeRepository grades,
			AdaptationRepository adaptations) {
		this.userService = userService;
		this.goals = goals;
		this.grades = grades;
		this.adaptations = adaptations;
	}

	@Transactional(readOnly = true)
	public PageResponse<GoalResponse> list(Long userId, GoalStatus status, Pageable pageable) {
		User user = userService.getCurrent(userId);
		var page = status == null ? goals.findByUserIdOrderByCreatedAtDesc(user.getId(), pageable)
				: goals.findByUserIdAndStatusOrderByCreatedAtDesc(user.getId(), status, pageable);
		return PageResponse.from(page, GoalResponse::from);
	}

	/** All goals of an athlete, for callers that have already checked access (e.g. the coach view). */
	@Transactional(readOnly = true)
	public List<GoalResponse> listAll(Long athleteId) {
		return goals.findByUserIdOrderByCreatedAtDesc(athleteId).stream().map(GoalResponse::from).toList();
	}

	@Transactional(readOnly = true)
	public GoalResponse get(Long userId, Long goalId) {
		return GoalResponse.from(find(userId, goalId));
	}

	@Transactional
	public GoalResponse create(Long userId, GoalRequests.CreateGoal request) {
		User user = userService.getCurrent(userId);
		Goal goal = new Goal(user, request.title().trim());
		goal.setDescription(blankToNull(request.description()));
		goal.setDiscipline(request.discipline());
		goal.setTargetGrade(request.targetGradeId() == null ? null : findGrade(request.targetGradeId()));
		goal.setTargetDate(request.targetDate());
		if (request.adaptations() != null) {
			goal.replaceAdaptations(resolveAdaptations(request.adaptations()));
		}
		requireGradeMatchesDiscipline(goal);
		return GoalResponse.from(goals.save(goal));
	}

	@Transactional
	public GoalResponse update(Long userId, Long goalId, GoalRequests.UpdateGoal request) {
		Goal goal = find(userId, goalId);
		if (request.title() != null) {
			goal.setTitle(request.title().trim());
		}
		if (request.description() != null) {
			goal.setDescription(blankToNull(request.description().orElse(null)));
		}
		if (request.discipline() != null) {
			goal.setDiscipline(request.discipline().orElse(null));
		}
		if (request.targetGradeId() != null) {
			goal.setTargetGrade(request.targetGradeId().map(this::findGrade).orElse(null));
		}
		if (request.targetDate() != null) {
			goal.setTargetDate(request.targetDate().orElse(null));
		}
		if (request.status() != null) {
			goal.setStatus(request.status());
		}
		if (request.adaptations() != null) {
			goal.replaceAdaptations(resolveAdaptations(request.adaptations()));
		}
		requireGradeMatchesDiscipline(goal);
		return GoalResponse.from(goal);
	}

	@Transactional
	public void delete(Long userId, Long goalId) {
		goals.delete(find(userId, goalId));
	}

	private Goal find(Long userId, Long goalId) {
		User user = userService.getCurrent(userId);
		return goals.findByIdAndUserId(goalId, user.getId())
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "goal-not-found", "Goal not found."));
	}

	private Grade findGrade(Long gradeId) {
		return grades.findWithSystemById(gradeId)
			.orElseThrow(() -> new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "unknown-grade",
					"Grade " + gradeId + " does not exist."));
	}

	private List<GoalAdaptation> resolveAdaptations(List<AdaptationTarget> targets) {
		Set<String> seen = new HashSet<>();
		for (AdaptationTarget target : targets) {
			if (!seen.add(target.code())) {
				throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "duplicate-adaptation",
						"Adaptation " + target.code() + " is listed more than once.");
			}
		}
		Map<String, Adaptation> byCode = adaptations.findByCodeIn(seen)
			.stream()
			.collect(Collectors.toMap(Adaptation::getCode, Function.identity()));
		if (byCode.size() != seen.size()) {
			Set<String> unknown = new TreeSet<>(seen);
			unknown.removeAll(byCode.keySet());
			throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "unknown-adaptation",
					"Unknown adaptations: " + String.join(", ", unknown));
		}
		return targets.stream()
			.map(target -> new GoalAdaptation(byCode.get(target.code()), target.priority()))
			.toList();
	}

	/** A V7 target makes no sense on a sport goal: the grade's scale must suit the discipline. */
	private static void requireGradeMatchesDiscipline(Goal goal) {
		if (goal.getTargetGrade() == null || goal.getDiscipline() == null) {
			return;
		}
		GradeScale expected = goal.getDiscipline().gradeScale();
		GradeScale actual = goal.getTargetGrade().getSystem().getScale();
		if (expected != null && expected != actual) {
			throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "grade-discipline-mismatch",
					"A " + goal.getDiscipline().name().toLowerCase(Locale.ROOT) + " goal needs a "
							+ expected.name().toLowerCase(Locale.ROOT) + " grade.");
		}
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

}
