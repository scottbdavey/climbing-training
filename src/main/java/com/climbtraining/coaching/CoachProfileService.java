package com.climbtraining.coaching;

import com.climbtraining.coaching.CoachingResponses.CoachProfileResponse;
import com.climbtraining.coaching.CoachingResponses.Speciality;
import com.climbtraining.common.error.ApiException;
import com.climbtraining.user.User;
import com.climbtraining.user.UserService;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CoachProfileService {

	private final UserService userService;

	private final CoachProfileRepository profiles;

	private final CoachSpecialityRepository specialities;

	private final CoachClientRepository relationships;

	public CoachProfileService(UserService userService, CoachProfileRepository profiles,
			CoachSpecialityRepository specialities, CoachClientRepository relationships) {
		this.userService = userService;
		this.profiles = profiles;
		this.specialities = specialities;
		this.relationships = relationships;
	}

	@Transactional(readOnly = true)
	public List<Speciality> listSpecialities() {
		return specialities.findAllByOrderByNameAsc().stream().map(Speciality::from).toList();
	}

	@Transactional(readOnly = true)
	public CoachProfileResponse get(Long userId) {
		User user = userService.getCurrent(userId);
		return CoachProfileResponse.from(profiles.findByUserId(user.getId()).orElseThrow(CoachProfileService::notACoach));
	}

	/** Creates the profile (making the user a coach) or replaces its contents. */
	@Transactional
	public CoachProfileResponse upsert(Long userId, CoachingRequests.UpsertCoachProfile request) {
		User user = userService.getCurrent(userId);
		List<CoachSpeciality> selected = specialities.findByCodeIn(request.specialities());
		if (selected.size() != request.specialities().size()) {
			Set<String> unknown = new TreeSet<>(request.specialities());
			selected.forEach(speciality -> unknown.remove(speciality.getCode()));
			throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "unknown-speciality",
					"Unknown specialities: " + String.join(", ", unknown));
		}
		CoachProfile profile = profiles.findByUserId(user.getId()).orElseGet(() -> new CoachProfile(user));
		String bio = request.bio() == null || request.bio().isBlank() ? null : request.bio().trim();
		profile.update(bio, request.acceptingClients() == null || request.acceptingClients(), selected);
		return CoachProfileResponse.from(profiles.save(profile));
	}

	/** Stops being a coach. Active clients must be ended first so their schedules aren't silently orphaned. */
	@Transactional
	public void delete(Long userId) {
		User user = userService.getCurrent(userId);
		CoachProfile profile = profiles.findByUserId(user.getId()).orElseThrow(CoachProfileService::notACoach);
		if (relationships.hasActiveClients(user.getId())) {
			throw new ApiException(HttpStatus.CONFLICT, "coach-has-active-clients",
					"End your active client relationships before removing your coach profile.");
		}
		profiles.delete(profile);
	}

	private static ApiException notACoach() {
		return new ApiException(HttpStatus.NOT_FOUND, "not-a-coach", "You do not have a coach profile.");
	}

}
