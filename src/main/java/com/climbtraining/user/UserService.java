package com.climbtraining.user;

import com.climbtraining.common.error.ApiException;
import com.climbtraining.reference.GradeScale;
import com.climbtraining.reference.ReferenceDataService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

	private final UserRepository users;

	private final ReferenceDataService referenceData;

	public UserService(UserRepository users, ReferenceDataService referenceData) {
		this.users = users;
		this.referenceData = referenceData;
	}

	/** Resolves the user behind an access token; a deleted or missing user invalidates the token. */
	@Transactional(readOnly = true)
	public User getCurrent(Long userId) {
		return users.findById(userId)
			.filter(User::isActive)
			.orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "invalid-token",
					"The access token no longer refers to an active user."));
	}

	@Transactional
	public User updateMe(Long userId, UpdateMeRequest request) {
		User user = getCurrent(userId);
		if (request.displayName() != null) {
			user.setDisplayName(request.displayName().trim());
		}
		if (request.timezone() != null) {
			user.setTimezone(Timezones.requireValid(request.timezone()));
		}
		if (request.unitPreference() != null) {
			user.setUnitPreference(request.unitPreference());
		}
		if (request.bodyWeightKg() != null) {
			user.setBodyWeightKg(request.bodyWeightKg());
		}
		if (request.preferredBoulderGradeSystem() != null) {
			user.setPreferredBoulderGradeSystem(
					referenceData.requireSystem(request.preferredBoulderGradeSystem(), GradeScale.BOULDER));
		}
		if (request.preferredRouteGradeSystem() != null) {
			user.setPreferredRouteGradeSystem(
					referenceData.requireSystem(request.preferredRouteGradeSystem(), GradeScale.ROUTE));
		}
		return user;
	}

}
