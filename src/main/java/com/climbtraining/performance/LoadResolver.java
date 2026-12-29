package com.climbtraining.performance;

import com.climbtraining.exercise.Exercise;
import com.climbtraining.plan.GripType;
import com.climbtraining.plan.LoadType;
import com.climbtraining.user.User;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Component;

/**
 * Turns percentage loads into kilograms at read time (SPEC §4.12, §7.2). {@code PERCENT_MAX} takes the given
 * percentage of the latest matching test's recorded load (added or assisted kg, in the same terms);
 * {@code PERCENT_BODYWEIGHT} of the athlete's current body weight. Stored prescriptions stay as percentages.
 */
@Component
public class LoadResolver {

	private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

	private final PerformanceTestRepository tests;

	public LoadResolver(PerformanceTestRepository tests) {
		this.tests = tests;
	}

	/**
	 * {@code valueKg} null means it couldn't be resolved; {@code warning} says why ({@code no-matching-test},
	 * {@code bodyweight-max}, {@code no-body-weight}).
	 */
	public record ResolvedLoad(LoadType loadType, BigDecimal valueKg, Long resolvedFromTestId, LocalDate testedOn,
			String warning) {

	}

	/** The conditions a prescription states; null fields are wildcards when matching tests. */
	public record Conditions(Integer edgeMm, GripType gripType, Integer durationSeconds, Integer reps) {

	}

	public ForAthlete forAthlete(User athlete) {
		return new ForAthlete(athlete);
	}

	/** Resolves for one athlete, loading each exercise's tests once per response. */
	public final class ForAthlete {

		private final User athlete;

		private final Map<Long, List<PerformanceTest>> byExercise = new HashMap<>();

		private ForAthlete(User athlete) {
			this.athlete = athlete;
		}

		/** Null when the load isn't a percentage, so there is nothing to resolve. */
		public ResolvedLoad resolve(Exercise exercise, LoadType loadType, BigDecimal percent, Conditions conditions) {
			if (percent == null) {
				return null;
			}
			if (loadType == LoadType.PERCENT_BODYWEIGHT) {
				BigDecimal bodyWeight = athlete.getBodyWeightKg();
				return bodyWeight == null ? new ResolvedLoad(LoadType.ADDED_KG, null, null, null, "no-body-weight")
						: new ResolvedLoad(LoadType.ADDED_KG, percentOf(bodyWeight, percent), null, null, null);
			}
			if (loadType != LoadType.PERCENT_MAX) {
				return null;
			}
			PerformanceTest test = byExercise
				.computeIfAbsent(exercise.getId(), id -> tests.findForAthlete(athlete.getId(), id))
				.stream()
				.filter(t -> matches(t, conditions))
				.findFirst()
				.orElse(null);
			if (test == null) {
				return new ResolvedLoad(null, null, null, null, "no-matching-test");
			}
			if (test.getLoadValue() == null) {
				// A bodyweight max can't be scaled down into a load.
				return new ResolvedLoad(test.getLoadType(), null, test.getId(), test.getTestedOn(), "bodyweight-max");
			}
			return new ResolvedLoad(test.getLoadType(), percentOf(test.getLoadValue(), percent), test.getId(),
					test.getTestedOn(), null);
		}

	}

	private static boolean matches(PerformanceTest test, Conditions wanted) {
		return (wanted.edgeMm() == null || Objects.equals(wanted.edgeMm(), test.getEdgeMm()))
				&& (wanted.gripType() == null || wanted.gripType() == test.getGripType())
				&& (wanted.durationSeconds() == null || Objects.equals(wanted.durationSeconds(), test.getDurationSeconds()))
				&& (wanted.reps() == null || Objects.equals(wanted.reps(), test.getReps()));
	}

	private static BigDecimal percentOf(BigDecimal base, BigDecimal percent) {
		return base.multiply(percent).divide(HUNDRED, 2, RoundingMode.HALF_UP);
	}

}
