package com.climbtraining.coaching;

import com.climbtraining.coaching.CoachingResponses.CoachProfileResponse;
import com.climbtraining.coaching.CoachingResponses.Speciality;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class CoachProfileController {

	private final CoachProfileService coachProfiles;

	CoachProfileController(CoachProfileService coachProfiles) {
		this.coachProfiles = coachProfiles;
	}

	@GetMapping("/coach-specialities")
	List<Speciality> specialities() {
		return coachProfiles.listSpecialities();
	}

	@GetMapping("/me/coach-profile")
	CoachProfileResponse get(@AuthenticationPrincipal Jwt jwt) {
		return coachProfiles.get(Long.valueOf(jwt.getSubject()));
	}

	@PutMapping("/me/coach-profile")
	CoachProfileResponse upsert(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody CoachingRequests.UpsertCoachProfile request) {
		return coachProfiles.upsert(Long.valueOf(jwt.getSubject()), request);
	}

	@DeleteMapping("/me/coach-profile")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@AuthenticationPrincipal Jwt jwt) {
		coachProfiles.delete(Long.valueOf(jwt.getSubject()));
	}

}
