package com.climbtraining.exercise;

import com.climbtraining.coaching.CoachProfileRepository;
import com.climbtraining.common.error.ApiException;
import com.climbtraining.common.web.PageResponse;
import com.climbtraining.exercise.ExerciseResponses.ExerciseDetail;
import com.climbtraining.exercise.ExerciseResponses.ExerciseSummary;
import com.climbtraining.exercise.ExerciseResponses.VideoResponse;
import com.climbtraining.reference.Adaptation;
import com.climbtraining.reference.AdaptationRepository;
import com.climbtraining.reference.BodyArea;
import com.climbtraining.reference.Equipment;
import com.climbtraining.reference.EquipmentRepository;
import com.climbtraining.user.SystemRole;
import com.climbtraining.user.User;
import com.climbtraining.user.UserService;
import java.net.URI;
import java.net.URISyntaxException;
import java.text.Normalizer;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The exercise library (SPEC §4.8, §6.1). Global exercises are readable by everyone and writable by admins;
 * private exercises belong to the coach who created them. Exercises a user can't see are reported as
 * {@code 404}; ones they can see but not change as {@code 403}.
 */
@Service
public class ExerciseService {

	private static final int MAX_SLUG_LENGTH = 100;

	private final UserService userService;

	private final ExerciseRepository exercises;

	private final CoachProfileRepository coachProfiles;

	private final AdaptationRepository adaptations;

	private final EquipmentRepository equipment;

	private final Clock clock;

	public ExerciseService(UserService userService, ExerciseRepository exercises,
			CoachProfileRepository coachProfiles, AdaptationRepository adaptations, EquipmentRepository equipment,
			Clock clock) {
		this.userService = userService;
		this.exercises = exercises;
		this.coachProfiles = coachProfiles;
		this.adaptations = adaptations;
		this.equipment = equipment;
		this.clock = clock;
	}

	public record SearchCriteria(ExerciseCategory category, String query, String adaptation, String equipment) {

	}

	@Transactional(readOnly = true)
	public PageResponse<ExerciseSummary> search(Long userId, SearchCriteria criteria, Pageable pageable) {
		User user = userService.getCurrent(userId);
		return PageResponse.from(exercises.search(user.getId(), criteria.category(), likePattern(criteria.query()),
				blankToNull(criteria.adaptation()), blankToNull(criteria.equipment()), pageable),
				ExerciseSummary::from);
	}

	/** Soft-deleted exercises are still returned here (with {@code deletedAt}) so history can resolve them. */
	@Transactional(readOnly = true)
	public ExerciseDetail get(Long userId, Long exerciseId) {
		User user = userService.getCurrent(userId);
		return ExerciseDetail.from(findVisible(exerciseId, user));
	}

	/** Admins create GLOBAL exercises; coaches create PRIVATE ones in their own library. */
	@Transactional
	public ExerciseDetail create(Long userId, ExerciseRequests.CreateExercise request) {
		User user = userService.getCurrent(userId);
		String name = request.name().trim();
		String base = slugify(name);
		Exercise exercise;
		if (isAdmin(user)) {
			exercise = Exercise.global(uniqueSlug(base, slug -> exercises.globalSlugExists(slug)), name,
					request.category());
		}
		else if (coachProfiles.existsByUserId(user.getId())) {
			exercise = Exercise.privateTo(user,
					uniqueSlug(base, slug -> exercises.privateSlugExists(user.getId(), slug)), name,
					request.category());
		}
		else {
			throw new ApiException(HttpStatus.FORBIDDEN, "coach-profile-required",
					"Only coaches can create exercises; create a coach profile first.");
		}
		exercise.setDescription(blankToNull(request.description()));
		if (request.defaultMetrics() != null) {
			exercise.replaceMetrics(request.defaultMetrics());
		}
		return ExerciseDetail.from(exercises.save(exercise));
	}

	@Transactional
	public ExerciseDetail update(Long userId, Long exerciseId, ExerciseRequests.UpdateExercise request) {
		Exercise exercise = findEditable(userId, exerciseId);
		if (request.name() != null) {
			exercise.setName(request.name().trim());
		}
		if (request.description() != null) {
			exercise.setDescription(blankToNull(request.description().orElse(null)));
		}
		if (request.category() != null) {
			exercise.setCategory(request.category());
		}
		if (request.defaultMetrics() != null) {
			exercise.replaceMetrics(request.defaultMetrics());
		}
		return ExerciseDetail.from(exercise);
	}

	/** Always a soft delete: the exercise disappears from search but stays resolvable (SPEC §9). */
	@Transactional
	public void delete(Long userId, Long exerciseId) {
		findEditable(userId, exerciseId).softDelete(clock.instant());
	}

	@Transactional
	public ExerciseDetail replaceInstructions(Long userId, Long exerciseId,
			List<ExerciseRequests.Instruction> request) {
		Exercise exercise = findEditable(userId, exerciseId);
		List<ExerciseInstruction> steps = new ArrayList<>();
		for (int i = 0; i < request.size(); i++) {
			ExerciseRequests.Instruction step = request.get(i);
			steps.add(new ExerciseInstruction(i + 1, step.text().trim(), blankToNull(step.cue()),
					blankToNull(step.safetyNote())));
		}
		exercise.replaceInstructions(steps);
		return ExerciseDetail.from(exercise);
	}

	@Transactional
	public ExerciseDetail replaceAdaptations(Long userId, Long exerciseId,
			List<ExerciseRequests.AdaptationEntry> request) {
		Exercise exercise = findEditable(userId, exerciseId);
		Map<String, Adaptation> byCode = resolveCodes(
				request.stream().map(ExerciseRequests.AdaptationEntry::code).toList(), adaptations::findByCodeIn,
				Adaptation::getCode, "adaptation");
		exercise.replaceAdaptations(request.stream()
			.map(entry -> new ExerciseAdaptation(byCode.get(entry.code()), entry.emphasis()))
			.toList());
		return ExerciseDetail.from(exercise);
	}

	@Transactional
	public ExerciseDetail replaceEquipment(Long userId, Long exerciseId, ExerciseRequests.EquipmentGroups request) {
		Exercise exercise = findEditable(userId, exerciseId);
		List<List<String>> groups = request.groups() == null ? List.of() : request.groups();
		Map<String, Equipment> byCode = resolveCodes(groups.stream().flatMap(List::stream).toList(),
				equipment::findByCodeIn, Equipment::getCode, "equipment");
		List<EquipmentRequirement> requirements = new ArrayList<>();
		for (int g = 0; g < groups.size(); g++) {
			for (String code : groups.get(g)) {
				requirements.add(new EquipmentRequirement(byCode.get(code), g + 1));
			}
		}
		exercise.replaceEquipment(requirements);
		return ExerciseDetail.from(exercise);
	}

	@Transactional
	public ExerciseDetail replaceBodyAreas(Long userId, Long exerciseId,
			List<ExerciseRequests.BodyAreaEntry> request) {
		Exercise exercise = findEditable(userId, exerciseId);
		requireUnique(request.stream().map(ExerciseRequests.BodyAreaEntry::bodyArea).map(BodyArea::name).toList(),
				"body area");
		exercise.replaceBodyAreas(request.stream()
			.map(entry -> new ExerciseBodyArea(entry.bodyArea(), entry.loadLevel()))
			.toList());
		return ExerciseDetail.from(exercise);
	}

	/**
	 * Variations must be visible to the editor and not deleted. A global exercise may only point at global
	 * variations, otherwise a coach's private exercise would leak into everyone's library.
	 */
	@Transactional
	public ExerciseDetail replaceVariations(Long userId, Long exerciseId,
			List<ExerciseRequests.VariationEntry> request) {
		User user = userService.getCurrent(userId);
		Exercise exercise = findEditable(user, exerciseId);
		requireUnique(request.stream().map(entry -> String.valueOf(entry.exerciseId())).toList(), "variation");
		List<ExerciseVariation> variations = new ArrayList<>();
		for (ExerciseRequests.VariationEntry entry : request) {
			if (entry.exerciseId().equals(exercise.getId())) {
				throw unprocessable("self-variation", "An exercise cannot be a variation of itself.");
			}
			Exercise target = findUsable(entry.exerciseId(), user);
			if (exercise.isGlobal() && !target.isGlobal()) {
				throw unprocessable("private-variation-on-global",
						"Global exercises can only list global exercises as variations.");
			}
			variations.add(new ExerciseVariation(target, entry.relation()));
		}
		exercise.replaceVariations(variations);
		return ExerciseDetail.from(exercise);
	}

	@Transactional
	public VideoResponse addVideo(Long userId, Long exerciseId, ExerciseRequests.AddVideo request) {
		User user = userService.getCurrent(userId);
		Exercise exercise = findEditable(user, exerciseId);
		URI uri = parseHttpsUrl(request.url().trim());
		if (request.startSeconds() != null && request.endSeconds() != null
				&& request.endSeconds() <= request.startSeconds()) {
			throw unprocessable("invalid-video-range", "endSeconds must be after startSeconds.");
		}
		ExerciseVideo video = exercise.addVideo(uri.toString(), VideoProvider.detect(uri),
				blankToNull(request.title()), request.startSeconds(), request.endSeconds(), user);
		exercises.flush();
		return VideoResponse.from(video);
	}

	@Transactional
	public void removeVideo(Long userId, Long exerciseId, Long videoId) {
		Exercise exercise = findEditable(userId, exerciseId);
		if (!exercise.removeVideo(videoId)) {
			throw new ApiException(HttpStatus.NOT_FOUND, "video-not-found", "Video not found.");
		}
	}

	/**
	 * An exercise the user may put in a prescription: visible to them and not deleted. Unknown, invisible
	 * and deleted exercises all read as {@code unknown-exercise}.
	 */
	@Transactional(readOnly = true)
	public Exercise findUsable(Long exerciseId, User user) {
		return exercises.findById(exerciseId)
			.filter(exercise -> canView(exercise, user) && !exercise.isDeleted())
			.orElseThrow(() -> unprocessable("unknown-exercise", "Exercise " + exerciseId + " does not exist."));
	}

	/** The exercise if the user may see it, else {@code 404} (deleted ones included, for history). */
	public Exercise findVisible(Long exerciseId, User user) {
		return exercises.findById(exerciseId)
			.filter(exercise -> canView(exercise, user))
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "exercise-not-found", "Exercise not found."));
	}

	private Exercise findEditable(Long userId, Long exerciseId) {
		return findEditable(userService.getCurrent(userId), exerciseId);
	}

	private Exercise findEditable(User user, Long exerciseId) {
		Exercise exercise = findVisible(exerciseId, user);
		boolean allowed = exercise.isGlobal() ? isAdmin(user) : exercise.isOwnedBy(user);
		if (!allowed) {
			throw new ApiException(HttpStatus.FORBIDDEN, "exercise-forbidden",
					"Only administrators can change global exercises.");
		}
		if (exercise.isDeleted()) {
			throw new ApiException(HttpStatus.CONFLICT, "exercise-deleted", "This exercise has been deleted.");
		}
		return exercise;
	}

	/**
	 * Global, owned, or a private exercise used in a plan the user can read (SPEC §6.1). Search only covers
	 * global and owned exercises; shared ones are reachable through the plans that use them.
	 */
	private boolean canView(Exercise exercise, User user) {
		return exercise.isGlobal() || exercise.isOwnedBy(user)
				|| exercises.isReferencedInPlanVisibleTo(exercise.getId(), user.getId());
	}

	private static boolean isAdmin(User user) {
		return user.getSystemRole() == SystemRole.ADMIN;
	}

	private <T> Map<String, T> resolveCodes(List<String> codes, Function<Collection<String>, List<T>> lookup,
			Function<T, String> codeOf, String kind) {
		requireUnique(codes, kind);
		Map<String, T> byCode = lookup.apply(codes).stream().collect(Collectors.toMap(codeOf, Function.identity()));
		if (byCode.size() != codes.size()) {
			Set<String> unknown = new TreeSet<>(codes);
			unknown.removeAll(byCode.keySet());
			throw unprocessable("unknown-" + kind, "Unknown " + kind + ": " + String.join(", ", unknown));
		}
		return byCode;
	}

	private static void requireUnique(List<String> values, String kind) {
		Set<String> seen = new HashSet<>();
		for (String value : values) {
			if (!seen.add(value)) {
				throw unprocessable("duplicate-" + kind.replace(' ', '-'),
						"'" + value + "' is listed more than once.");
			}
		}
	}

	private static URI parseHttpsUrl(String url) {
		try {
			URI uri = new URI(url);
			if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null) {
				throw unprocessable("invalid-video-url", "Video URLs must be absolute https:// links.");
			}
			return uri;
		}
		catch (URISyntaxException ex) {
			throw unprocessable("invalid-video-url", "Video URLs must be absolute https:// links.");
		}
	}

	/** Lower-case ASCII words joined by hyphens, e.g. "Max hangs (20 mm)" becomes "max-hangs-20-mm". */
	static String slugify(String name) {
		String ascii = Normalizer.normalize(name, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
		String slug = ascii.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("(^-+|-+$)", "");
		if (slug.length() > MAX_SLUG_LENGTH) {
			slug = slug.substring(0, MAX_SLUG_LENGTH).replaceAll("-+$", "");
		}
		return slug.isEmpty() ? "exercise" : slug;
	}

	private static String uniqueSlug(String base, Predicate<String> taken) {
		String slug = base;
		for (int suffix = 2; taken.test(slug); suffix++) {
			slug = base + "-" + suffix;
		}
		return slug;
	}

	private static String likePattern(String query) {
		String trimmed = blankToNull(query);
		if (trimmed == null) {
			return null;
		}
		String escaped = trimmed.toLowerCase(Locale.ROOT)
			.replace("\\", "\\\\")
			.replace("%", "\\%")
			.replace("_", "\\_");
		return "%" + escaped + "%";
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

	private static ApiException unprocessable(String type, String detail) {
		return new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, type, detail);
	}

}
