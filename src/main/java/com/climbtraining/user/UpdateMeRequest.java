package com.climbtraining.user;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/** Partial update: null fields are left unchanged. */
public record UpdateMeRequest(@Size(min = 1, max = 100) @Pattern(regexp = ".*\\S.*") String displayName,
		String timezone, UnitPreference unitPreference,
		@DecimalMin("20.00") @DecimalMax("300.00") BigDecimal bodyWeightKg, String preferredBoulderGradeSystem,
		String preferredRouteGradeSystem) {

}
