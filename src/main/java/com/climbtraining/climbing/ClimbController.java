package com.climbtraining.climbing;

import com.climbtraining.climbing.ClimbResponses.ClimbResponse;
import com.climbtraining.common.web.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in user's climbs and projects (SPEC §4.6). */
@RestController
@RequestMapping("/api/v1/me/climbs")
class ClimbController {

	private final ClimbService climbs;

	ClimbController(ClimbService climbs) {
		this.climbs = climbs;
	}

	@GetMapping
	PageResponse<ClimbResponse> list(@AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) Boolean project,
			@RequestParam(required = false) ClimbDiscipline discipline, @RequestParam(required = false) String q,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return climbs.list(userId(jwt), project, discipline, q, PageRequest.of(page, size));
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	ClimbResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ClimbRequests.CreateClimb request) {
		return climbs.create(userId(jwt), request);
	}

	@GetMapping("/{id}")
	ClimbResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return climbs.get(userId(jwt), id);
	}

	@PatchMapping("/{id}")
	ClimbResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody ClimbRequests.UpdateClimb request) {
		return climbs.update(userId(jwt), id, request);
	}

	private static Long userId(Jwt jwt) {
		return Long.valueOf(jwt.getSubject());
	}

}
