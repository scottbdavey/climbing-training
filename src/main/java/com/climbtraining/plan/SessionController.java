package com.climbtraining.plan;

import com.climbtraining.plan.PlanRequests.SetRequest;
import com.climbtraining.plan.PlanResponses.SessionDetail;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.List;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Planned sessions and prescriptions. Prescription endpoints return the whole session. */
@RestController
@RequestMapping("/api/v1")
class SessionController {

	private final SessionService sessions;

	SessionController(SessionService sessions) {
		this.sessions = sessions;
	}

	@PostMapping("/weeks/{weekId}/sessions")
	@ResponseStatus(HttpStatus.CREATED)
	SessionDetail create(@AuthenticationPrincipal Jwt jwt, @PathVariable Long weekId,
			@Valid @RequestBody PlanRequests.CreateSession request) {
		return sessions.create(userId(jwt), weekId, request);
	}

	@GetMapping("/sessions/{id}")
	SessionDetail get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return sessions.get(userId(jwt), id);
	}

	@PatchMapping("/sessions/{id}")
	SessionDetail update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody PlanRequests.UpdateSession request) {
		return sessions.update(userId(jwt), id, request);
	}

	@DeleteMapping("/sessions/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		sessions.cancel(userId(jwt), id);
	}

	@PostMapping("/sessions/{id}/prescriptions")
	@ResponseStatus(HttpStatus.CREATED)
	SessionDetail addPrescription(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody PlanRequests.CreatePrescription request) {
		return sessions.addPrescription(userId(jwt), id, request);
	}

	@PatchMapping("/prescriptions/{id}")
	SessionDetail updatePrescription(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody PlanRequests.UpdatePrescription request) {
		return sessions.updatePrescription(userId(jwt), id, request);
	}

	@DeleteMapping("/prescriptions/{id}")
	SessionDetail deletePrescription(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return sessions.deletePrescription(userId(jwt), id);
	}

	@PutMapping("/prescriptions/{id}/sets")
	SessionDetail replaceSets(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@RequestBody @Size(max = 30) List<@Valid SetRequest> request) {
		return sessions.replaceSets(userId(jwt), id, request);
	}

	private static Long userId(Jwt jwt) {
		return Long.valueOf(jwt.getSubject());
	}

}
