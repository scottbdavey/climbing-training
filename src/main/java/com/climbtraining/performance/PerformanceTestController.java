package com.climbtraining.performance;

import com.climbtraining.performance.PerformanceResponses.TestResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Performance tests (maxes) for an athlete (SPEC §4.12). */
@RestController
@RequestMapping("/api/v1")
class PerformanceTestController {

	private final PerformanceTestService tests;

	PerformanceTestController(PerformanceTestService tests) {
		this.tests = tests;
	}

	@GetMapping("/athletes/{athleteId}/performance-tests")
	List<TestResponse> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long athleteId,
			@RequestParam(required = false) Long exerciseId) {
		return tests.list(userId(jwt), athleteId, exerciseId);
	}

	@PostMapping("/athletes/{athleteId}/performance-tests")
	@ResponseStatus(HttpStatus.CREATED)
	TestResponse create(@AuthenticationPrincipal Jwt jwt, @PathVariable Long athleteId,
			@Valid @RequestBody PerformanceRequests.CreateTest request) {
		return tests.create(userId(jwt), athleteId, request);
	}

	@PatchMapping("/performance-tests/{id}")
	TestResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody PerformanceRequests.UpdateTest request) {
		return tests.update(userId(jwt), id, request);
	}

	@DeleteMapping("/performance-tests/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		tests.delete(userId(jwt), id);
	}

	private static Long userId(Jwt jwt) {
		return Long.valueOf(jwt.getSubject());
	}

}
