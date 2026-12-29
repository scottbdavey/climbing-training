package com.climbtraining.recommendation;

import com.climbtraining.coaching.PermissionService;
import com.climbtraining.common.error.ApiException;
import com.climbtraining.exercise.AdaptationEmphasis;
import com.climbtraining.exercise.EquipmentRequirement;
import com.climbtraining.exercise.Exercise;
import com.climbtraining.exercise.ExerciseAdaptation;
import com.climbtraining.exercise.ExerciseBodyArea;
import com.climbtraining.exercise.ExerciseRepository;
import com.climbtraining.exercise.ExerciseService;
import com.climbtraining.exercise.ExerciseVariation;
import com.climbtraining.exercise.ExerciseVisibility;
import com.climbtraining.exercise.LoadLevel;
import com.climbtraining.exercise.VariationRelation;
import com.climbtraining.gym.Gym;
import com.climbtraining.gym.GymEquipment;
import com.climbtraining.gym.GymResponses.GymSummary;
import com.climbtraining.gym.GymService;
import com.climbtraining.gym.UserEquipment;
import com.climbtraining.gym.UserEquipmentRepository;
import com.climbtraining.gym.UserGym;
import com.climbtraining.gym.UserGymRepository;
import com.climbtraining.injury.Injury;
import com.climbtraining.injury.InjuryRepository;
import com.climbtraining.plan.PlanResponses.ExerciseRef;
import com.climbtraining.recommendation.SubstitutionResponses.Candidate;
import com.climbtraining.recommendation.SubstitutionResponses.Substitutions;
import com.climbtraining.reference.BodyArea;
import com.climbtraining.user.User;
import com.climbtraining.user.UserRepository;
import com.climbtraining.user.UserService;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Exercise substitutions (SPEC §5), computed from existing data: no recommendation tables.
 * <ol>
 * <li>Candidates: the exercise's declared variations plus visible exercises sharing a PRIMARY adaptation.</li>
 * <li>Equipment: every requirement group must be met by the athlete's own equipment or the gym's (the given
 * gym, else their primary gym).</li>
 * <li>Injuries: HIGH load on an actively injured area excludes a candidate; MODERATE demotes it. All
 * injuries count, including ones hidden from the requesting coach, who then gets a generic reason.</li>
 * <li>Ranking: shared PRIMARY adaptation 3, other shared adaptation 1, declared variation bonus, injury
 * penalty.</li>
 * </ol>
 */
@Service
public class SubstitutionService {

	static final String GENERIC_INJURY_REASON = "not ideal for this athlete right now";

	private static final int INJURY_PENALTY = 2;

	private final UserService userService;

	private final UserRepository users;

	private final PermissionService permissions;

	private final ExerciseService exerciseService;

	private final ExerciseRepository exercises;

	private final UserEquipmentRepository userEquipment;

	private final UserGymRepository userGyms;

	private final GymService gyms;

	private final InjuryRepository injuries;

	public SubstitutionService(UserService userService, UserRepository users, PermissionService permissions,
			ExerciseService exerciseService, ExerciseRepository exercises, UserEquipmentRepository userEquipment,
			UserGymRepository userGyms, GymService gyms, InjuryRepository injuries) {
		this.userService = userService;
		this.users = users;
		this.permissions = permissions;
		this.exerciseService = exerciseService;
		this.exercises = exercises;
		this.userEquipment = userEquipment;
		this.userGyms = userGyms;
		this.gyms = gyms;
		this.injuries = injuries;
	}

	@Transactional(readOnly = true)
	public Substitutions substitutions(Long userId, Long exerciseId, Long athleteId, Long gymId, int limit) {
		User viewer = userService.getCurrent(userId);
		User athlete = athleteId == null ? viewer : findAthlete(viewer, athleteId);
		boolean viewerIsAthlete = Objects.equals(viewer.getId(), athlete.getId());
		Exercise source = exerciseService.findVisible(exerciseId, viewer);

		// Private exercises: the coach's own, or (for the athlete) any of their active coaches'.
		Set<Long> owners = new HashSet<>(List.of(viewer.getId()));
		if (viewerIsAthlete) {
			owners.addAll(permissions.activeCoachIds(athlete.getId()));
		}

		Gym gym = gymId != null ? gyms.findCurrent(gymId)
				: userGyms.findByUserIdAndPrimaryTrue(athlete.getId()).map(UserGym::getGym).orElse(null);
		Map<String, String> available = availableEquipment(athlete, gym);

		List<Injury> active = injuries.findActive(athlete.getId());
		Set<Long> visibleInjuries = new HashSet<>();
		(viewerIsAthlete ? active : injuries.findVisibleTo(athlete.getId(), viewer.getId()))
			.forEach(i -> visibleInjuries.add(i.getId()));

		Map<Long, Scored> candidates = new LinkedHashMap<>();
		for (ExerciseVariation variation : source.getVariations()) {
			Exercise candidate = variation.getVariation();
			if (usable(candidate, owners)) {
				candidates.computeIfAbsent(candidate.getId(), id -> new Scored(candidate)).relation = variation
					.getRelation();
			}
		}
		Set<String> primary = new HashSet<>();
		source.getAdaptations()
			.stream()
			.filter(a -> a.getEmphasis() == AdaptationEmphasis.PRIMARY)
			.forEach(a -> primary.add(a.getAdaptation().getCode()));
		if (!primary.isEmpty()) {
			for (Exercise candidate : exercises.findSharingPrimaryAdaptation(source.getId(), primary, owners)) {
				candidates.computeIfAbsent(candidate.getId(), id -> new Scored(candidate));
			}
		}
		candidates.remove(source.getId());

		List<Candidate> ranked = new ArrayList<>();
		for (Scored scored : candidates.values()) {
			boolean sharesAdaptation = scoreAdaptations(scored, source);
			if (!sharesAdaptation && scored.relation == null) {
				continue;
			}
			if (!checkEquipment(scored, available) || !checkInjuries(scored, active, visibleInjuries)) {
				continue;
			}
			scoreRelation(scored);
			ranked.add(new Candidate(ref(scored.exercise), scored.relation, scored.score, scored.reasons));
		}
		ranked.sort(Comparator.comparingInt(Candidate::score)
			.reversed()
			.thenComparing(c -> c.exercise().name(), String.CASE_INSENSITIVE_ORDER));
		List<Candidate> top = ranked.stream().limit(limit).toList();
		return new Substitutions(ref(source), athlete.getId(), GymSummary.from(gym), List.copyOf(available.keySet()),
				top, top.isEmpty() ? "no-feasible-candidates" : null);
	}

	/** Candidate score from adaptations shared with the source; false when none are shared. */
	private static boolean scoreAdaptations(Scored scored, Exercise source) {
		Map<String, AdaptationEmphasis> wanted = new TreeMap<>();
		source.getAdaptations().forEach(a -> wanted.put(a.getAdaptation().getCode(), a.getEmphasis()));
		boolean shared = false;
		for (ExerciseAdaptation adaptation : scored.exercise.getAdaptations()) {
			AdaptationEmphasis sourceEmphasis = wanted.get(adaptation.getAdaptation().getCode());
			if (sourceEmphasis == null) {
				continue;
			}
			shared = true;
			boolean bothPrimary = sourceEmphasis == AdaptationEmphasis.PRIMARY
					&& adaptation.getEmphasis() == AdaptationEmphasis.PRIMARY;
			scored.score += bothPrimary ? 3 : 1;
			scored.reasons.add("matches " + (bothPrimary ? "PRIMARY " : "SECONDARY ")
					+ adaptation.getAdaptation().getCode());
		}
		return shared;
	}

	private static void scoreRelation(Scored scored) {
		if (scored.relation == null) {
			return;
		}
		scored.score += scored.relation == VariationRelation.ALTERNATIVE ? 3 : 2;
		scored.reasons.add(0, "declared " + scored.relation.name().toLowerCase(Locale.ROOT) + " variation");
	}

	/** Every requirement group needs one piece of available equipment; exercises without any always pass. */
	private static boolean checkEquipment(Scored scored, Map<String, String> available) {
		Map<Integer, List<EquipmentRequirement>> groups = new TreeMap<>();
		for (EquipmentRequirement requirement : scored.exercise.getEquipment()) {
			groups.computeIfAbsent(requirement.getGroup(), g -> new ArrayList<>()).add(requirement);
		}
		if (groups.isEmpty()) {
			scored.reasons.add("no equipment needed");
			return true;
		}
		for (List<EquipmentRequirement> group : groups.values()) {
			String met = group.stream()
				.map(r -> r.getEquipment().getCode())
				.filter(available::containsKey)
				.findFirst()
				.orElse(null);
			if (met == null) {
				return false;
			}
			scored.reasons.add("requires " + met + " (available " + available.get(met) + ")");
		}
		return true;
	}

	/** Excludes HIGH load on an actively injured area and demotes MODERATE load. */
	private static boolean checkInjuries(Scored scored, List<Injury> active, Set<Long> visible) {
		for (ExerciseBodyArea load : scored.exercise.getBodyAreas()) {
			for (Injury injury : active) {
				if (!sameArea(injury.getBodyArea(), load.getBodyArea())) {
					continue;
				}
				if (load.getLoadLevel() == LoadLevel.HIGH) {
					return false;
				}
				if (load.getLoadLevel() == LoadLevel.MODERATE) {
					scored.score -= INJURY_PENALTY;
					scored.reasons.add(visible.contains(injury.getId()) ? injuryReason(load.getBodyArea(), injury)
							: GENERIC_INJURY_REASON);
				}
			}
		}
		return true;
	}

	/** Names the injured area too when the load is on a neighbouring one (general finger load, A4 injury). */
	private static String injuryReason(BodyArea loaded, Injury injury) {
		return loaded == injury.getBodyArea() ? "moderate load on " + loaded + " (active injury)"
				: "moderate " + loaded + " load near an active " + injury.getBodyArea() + " injury";
	}

	/** FINGER_OTHER covers any finger injury, so finger loads aren't missed by pulley-specific tagging. */
	private static boolean sameArea(BodyArea injured, BodyArea loaded) {
		if (injured == loaded) {
			return true;
		}
		return isFinger(injured) && isFinger(loaded)
				&& (injured == BodyArea.FINGER_OTHER || loaded == BodyArea.FINGER_OTHER);
	}

	private static boolean isFinger(BodyArea area) {
		return area == BodyArea.FINGER_A2 || area == BodyArea.FINGER_A4 || area == BodyArea.FINGER_OTHER;
	}

	/** Equipment code → where it is ("at home", "portable", "at The Castle"), own kit first. */
	private Map<String, String> availableEquipment(User athlete, Gym gym) {
		Map<String, String> available = new TreeMap<>();
		for (UserEquipment item : userEquipment.findByUserIdOrderByIdAsc(athlete.getId())) {
			available.putIfAbsent(item.getEquipment().getCode(),
					switch (item.getLocation()) {
						case HOME -> "at home";
						case PORTABLE -> "portable";
					});
		}
		if (gym != null) {
			for (GymEquipment item : gym.getEquipment()) {
				available.putIfAbsent(item.getEquipment().getCode(), "at " + gym.getName());
			}
		}
		return available;
	}

	private static boolean usable(Exercise exercise, Set<Long> owners) {
		return !exercise.isDeleted() && (exercise.getVisibility() == ExerciseVisibility.GLOBAL
				|| (exercise.getOwner() != null && owners.contains(exercise.getOwner().getId())));
	}

	private User findAthlete(User viewer, Long athleteId) {
		return users.findById(athleteId)
			.filter(User::isActive)
			.filter(a -> a.getId().equals(viewer.getId()) || permissions.isActiveCoachOf(viewer.getId(), a.getId()))
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "athlete-not-found", "Athlete not found."));
	}

	private static ExerciseRef ref(Exercise exercise) {
		return new ExerciseRef(exercise.getId(), exercise.getSlug(), exercise.getName());
	}

	private static final class Scored {

		final Exercise exercise;

		VariationRelation relation;

		int score;

		final List<String> reasons = new ArrayList<>();

		Scored(Exercise exercise) {
			this.exercise = exercise;
		}

	}

}
