package com.climbtraining.recommendation;

import com.climbtraining.recommendation.SubstitutionResponses.Substitutions;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Exercise substitutions for an athlete (SPEC §5). {@code athleteId} defaults to the caller. */
@RestController
class SubstitutionController {

	private final SubstitutionService substitutions;

	SubstitutionController(SubstitutionService substitutions) {
		this.substitutions = substitutions;
	}

	@GetMapping("/api/v1/exercises/{id}/substitutions")
	Substitutions substitutions(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@RequestParam(required = false) Long athleteId, @RequestParam(required = false) Long gymId,
			@RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
		return substitutions.substitutions(Long.valueOf(jwt.getSubject()), id, athleteId, gymId, limit);
	}

}
