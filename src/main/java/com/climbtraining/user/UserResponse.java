package com.climbtraining.user;

import java.math.BigDecimal;
import java.time.Instant;

public record UserResponse(Long id, String email, String displayName, String timezone,
		UnitPreference unitPreference, BigDecimal bodyWeightKg, String preferredBoulderGradeSystem,
		String preferredRouteGradeSystem, SystemRole systemRole, boolean emailVerified, boolean healthDataConsent,
		Instant createdAt) {

	public static UserResponse from(User user) {
		return new UserResponse(user.getId(), user.getEmail(), user.getDisplayName(), user.getTimezone(),
				user.getUnitPreference(), user.getBodyWeightKg(), user.getPreferredBoulderGradeSystem(),
				user.getPreferredRouteGradeSystem(), user.getSystemRole(), user.isEmailVerified(),
				user.getHealthDataConsentAt() != null, user.getCreatedAt());
	}

}
