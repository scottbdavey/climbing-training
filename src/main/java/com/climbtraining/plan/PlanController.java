package com.climbtraining.plan;

import com.climbtraining.common.web.PageResponse;
import com.climbtraining.plan.PlanResponses.PlanDetail;
import com.climbtraining.plan.PlanResponses.PlanSummary;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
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

/** Plans and their structure. Structural endpoints return the whole plan so clients can re-render it. */
@RestController
@RequestMapping("/api/v1")
class PlanController {

	private final PlanService plans;

	PlanController(PlanService plans) {
		this.plans = plans;
	}

	@GetMapping("/athletes/{athleteId}/plans")
	PageResponse<PlanSummary> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long athleteId,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return plans.list(userId(jwt), athleteId, PageRequest.of(page, size));
	}

	@PostMapping("/athletes/{athleteId}/plans")
	@ResponseStatus(HttpStatus.CREATED)
	PlanDetail create(@AuthenticationPrincipal Jwt jwt, @PathVariable Long athleteId,
			@Valid @RequestBody PlanRequests.CreatePlan request) {
		return plans.create(userId(jwt), athleteId, request);
	}

	@GetMapping("/plans/{planId}")
	PlanDetail get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long planId) {
		return plans.get(userId(jwt), planId);
	}

	@PatchMapping("/plans/{planId}")
	PlanDetail update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long planId,
			@Valid @RequestBody PlanRequests.UpdatePlan request) {
		return plans.update(userId(jwt), planId, request);
	}

	@DeleteMapping("/plans/{planId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long planId) {
		plans.delete(userId(jwt), planId);
	}

	@PostMapping("/plans/{planId}/phases")
	@ResponseStatus(HttpStatus.CREATED)
	PlanDetail addPhase(@AuthenticationPrincipal Jwt jwt, @PathVariable Long planId,
			@Valid @RequestBody PlanRequests.CreatePhase request) {
		return plans.addPhase(userId(jwt), planId, request);
	}

	@PatchMapping("/phases/{id}")
	PlanDetail updatePhase(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody PlanRequests.UpdatePhase request) {
		return plans.updatePhase(userId(jwt), id, request);
	}

	@PostMapping("/phases/{id}/reorder")
	PlanDetail reorderPhase(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody PlanRequests.ReorderPhase request) {
		return plans.reorderPhase(userId(jwt), id, request.position());
	}

	@DeleteMapping("/phases/{id}")
	PlanDetail deletePhase(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return plans.deletePhase(userId(jwt), id);
	}

	@PostMapping("/phases/{phaseId}/weeks")
	@ResponseStatus(HttpStatus.CREATED)
	PlanDetail addWeek(@AuthenticationPrincipal Jwt jwt, @PathVariable Long phaseId,
			@Valid @RequestBody PlanRequests.CreateWeek request) {
		return plans.addWeek(userId(jwt), phaseId, request);
	}

	@PatchMapping("/weeks/{id}")
	PlanDetail updateWeek(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody PlanRequests.UpdateWeek request) {
		return plans.updateWeek(userId(jwt), id, request);
	}

	@DeleteMapping("/weeks/{id}")
	PlanDetail deleteWeek(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return plans.deleteWeek(userId(jwt), id);
	}

	private static Long userId(Jwt jwt) {
		return Long.valueOf(jwt.getSubject());
	}

}
