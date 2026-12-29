package com.climbtraining.plan;

import static org.assertj.core.api.Assertions.assertThat;

import com.climbtraining.user.User;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class PlanStructureTests {

	private static final LocalDate MONDAY = LocalDate.of(2027, 4, 5);

	private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

	@Test
	void weeksOverlapWithinSevenDaysEitherSide() {
		TrainingPlan plan = new TrainingPlan(user(), user(), "Plan");
		TrainingWeek week = plan.addPhase(PhaseType.BASE, "Base").addWeek(MONDAY);
		assertThat(week.overlaps(MONDAY.plusDays(6))).isTrue();
		assertThat(week.overlaps(MONDAY.minusDays(6))).isTrue();
		assertThat(week.overlaps(MONDAY.plusDays(7))).isFalse();
		assertThat(week.overlaps(MONDAY.minusDays(7))).isFalse();
		assertThat(week.getEndDate()).isEqualTo(MONDAY.plusDays(6));
	}

	@Test
	void movingAPhaseRenumbersContiguously() {
		TrainingPlan plan = new TrainingPlan(user(), user(), "Plan");
		TrainingPhase base = plan.addPhase(PhaseType.BASE, "Base");
		TrainingPhase strength = plan.addPhase(PhaseType.STRENGTH, "Strength");
		TrainingPhase peak = plan.addPhase(PhaseType.PEAK, "Peak");

		plan.movePhase(peak, 1);
		assertThat(peak.getSequence()).isEqualTo(1);
		assertThat(base.getSequence()).isEqualTo(2);
		assertThat(strength.getSequence()).isEqualTo(3);

		// Out-of-range positions clamp to the end.
		plan.movePhase(peak, 99);
		assertThat(peak.getSequence()).isEqualTo(3);

		plan.removePhase(base);
		assertThat(strength.getSequence()).isEqualTo(1);
		assertThat(peak.getSequence()).isEqualTo(2);
	}

	@Test
	void doseLoadValueMustMatchLoadType() {
		assertThat(valid(LoadType.BODYWEIGHT, null)).isTrue();
		assertThat(valid(LoadType.BODYWEIGHT, "5")).isFalse();
		assertThat(valid(LoadType.ADDED_KG, null)).isFalse();
		assertThat(valid(LoadType.ADDED_KG, "12.5")).isTrue();
		assertThat(valid(LoadType.RPE, "11")).isFalse();
		assertThat(valid(LoadType.PERCENT_MAX, "85")).isTrue();
		assertThat(valid(null, null)).isTrue();
	}

	private boolean valid(LoadType type, String value) {
		var dose = new PlanRequests.DoseRequest(null, type, value == null ? null : new BigDecimal(value), null, null,
				null, null, null, null);
		return validator.validate(dose).isEmpty();
	}

	private static User user() {
		return new User("x@example.com", "hash", "X", "Europe/London");
	}

}
