package com.climbtraining.actual;

import com.climbtraining.actual.ActualRequests.ActualSetRequest;
import com.climbtraining.actual.ActualResponses.ActualSessionDetail;
import com.climbtraining.actual.ActualResponses.ActualSessionSummary;
import com.climbtraining.actual.ActualResponses.ComplianceResponse;
import com.climbtraining.actual.ActualResponses.SuggestedLink;
import com.climbtraining.common.web.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Actual sessions, their links to scheduled sessions, logged exercises and compliance (SPEC §4.5, §6.4). */
@RestController
@RequestMapping("/api/v1")
class ActualController {

	private final ActualService actuals;

	ActualController(ActualService actuals) {
		this.actuals = actuals;
	}

	@GetMapping("/athletes/{athleteId}/actual-sessions")
	PageResponse<ActualSessionSummary> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long athleteId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return actuals.list(userId(jwt), athleteId, from, to, PageRequest.of(page, size));
	}

	@PostMapping("/athletes/{athleteId}/actual-sessions")
	@ResponseStatus(HttpStatus.CREATED)
	ActualSessionDetail create(@AuthenticationPrincipal Jwt jwt, @PathVariable Long athleteId,
			@Valid @RequestBody ActualRequests.CreateActualSession request) {
		return actuals.create(userId(jwt), athleteId, request);
	}

	@GetMapping("/actual-sessions/{id}")
	ActualSessionDetail get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return actuals.get(userId(jwt), id);
	}

	@PatchMapping("/actual-sessions/{id}")
	ActualSessionDetail update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody ActualRequests.UpdateActualSession request) {
		return actuals.update(userId(jwt), id, request);
	}

	@DeleteMapping("/actual-sessions/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		actuals.delete(userId(jwt), id);
	}

	@GetMapping("/actual-sessions/{id}/suggested-links")
	List<SuggestedLink> suggestedLinks(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return actuals.suggestedLinks(userId(jwt), id);
	}

	@PostMapping("/actual-sessions/{id}/links")
	@ResponseStatus(HttpStatus.CREATED)
	ActualSessionDetail link(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody ActualRequests.CreateLink request) {
		return actuals.link(userId(jwt), id, request);
	}

	@DeleteMapping("/actual-sessions/{id}/links/{scheduledSessionId}")
	ActualSessionDetail unlink(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@PathVariable Long scheduledSessionId) {
		return actuals.unlink(userId(jwt), id, scheduledSessionId);
	}

	@PostMapping("/actual-sessions/{id}/exercises")
	@ResponseStatus(HttpStatus.CREATED)
	ActualSessionDetail addExercise(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody ActualRequests.CreateActualExercise request) {
		return actuals.addExercise(userId(jwt), id, request);
	}

	@PatchMapping("/actual-exercises/{id}")
	ActualSessionDetail updateExercise(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody ActualRequests.UpdateActualExercise request) {
		return actuals.updateExercise(userId(jwt), id, request);
	}

	@DeleteMapping("/actual-exercises/{id}")
	ActualSessionDetail deleteExercise(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return actuals.deleteExercise(userId(jwt), id);
	}

	@PutMapping("/actual-exercises/{id}/sets")
	ActualSessionDetail replaceSets(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@RequestBody @Size(max = 50) List<@Valid ActualSetRequest> request) {
		return actuals.replaceSets(userId(jwt), id, request);
	}

	@GetMapping("/scheduled-sessions/{id}/compliance")
	ComplianceResponse compliance(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return actuals.compliance(userId(jwt), id);
	}

	private static Long userId(Jwt jwt) {
		return Long.valueOf(jwt.getSubject());
	}

}
