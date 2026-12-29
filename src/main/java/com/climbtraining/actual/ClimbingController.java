package com.climbtraining.actual;

import com.climbtraining.actual.ActualResponses.ActualSessionDetail;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Climbing sessions and attempts within actual sessions (SPEC §4.6). Each returns the whole actual session. */
@RestController
@RequestMapping("/api/v1")
class ClimbingController {

	private final ClimbingService climbing;

	ClimbingController(ClimbingService climbing) {
		this.climbing = climbing;
	}

	@PutMapping("/actual-sessions/{id}/climbing")
	ActualSessionDetail upsert(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody ActualRequests.UpsertClimbing request) {
		return climbing.upsert(userId(jwt), id, request);
	}

	@PostMapping("/climbing-sessions/{id}/attempts")
	@ResponseStatus(HttpStatus.CREATED)
	ActualSessionDetail addAttempt(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody ActualRequests.CreateAttempt request) {
		return climbing.addAttempt(userId(jwt), id, request);
	}

	@PatchMapping("/attempts/{id}")
	ActualSessionDetail updateAttempt(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody ActualRequests.UpdateAttempt request) {
		return climbing.updateAttempt(userId(jwt), id, request);
	}

	@DeleteMapping("/attempts/{id}")
	ActualSessionDetail deleteAttempt(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return climbing.deleteAttempt(userId(jwt), id);
	}

	private static Long userId(Jwt jwt) {
		return Long.valueOf(jwt.getSubject());
	}

}
