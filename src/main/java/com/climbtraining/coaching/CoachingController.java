package com.climbtraining.coaching;

import com.climbtraining.coaching.CoachingResponses.InviteResponse;
import com.climbtraining.coaching.CoachingResponses.RelationshipResponse;
import com.climbtraining.coaching.CoachingService.InviteBox;
import com.climbtraining.common.web.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class CoachingController {

	private final CoachingService coaching;

	private final ClientService clients;

	CoachingController(CoachingService coaching, ClientService clients) {
		this.coaching = coaching;
		this.clients = clients;
	}

	@PostMapping("/invites")
	@ResponseStatus(HttpStatus.CREATED)
	InviteResponse createInvite(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody CoachingRequests.CreateInvite request) {
		return coaching.createInvite(userId(jwt), request);
	}

	@GetMapping("/invites")
	PageResponse<InviteResponse> listInvites(@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "incoming") String direction,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return coaching.listInvites(userId(jwt), InviteBox.fromParam(direction), PageRequest.of(page, size));
	}

	@PostMapping("/invites/{id}/accept")
	RelationshipResponse accept(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return coaching.accept(userId(jwt), id);
	}

	@PostMapping("/invites/{id}/decline")
	InviteResponse decline(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return coaching.decline(userId(jwt), id);
	}

	@PostMapping("/invites/{id}/revoke")
	InviteResponse revoke(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return coaching.revoke(userId(jwt), id);
	}

	@PostMapping("/invites/redeem")
	RelationshipResponse redeem(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody CoachingRequests.RedeemInvite request) {
		return coaching.redeem(userId(jwt), request.code());
	}

	@GetMapping("/me/coaches")
	PageResponse<RelationshipResponse> coaches(@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return coaching.listCoaches(userId(jwt), PageRequest.of(page, size));
	}

	@GetMapping("/me/clients")
	PageResponse<RelationshipResponse> clients(@AuthenticationPrincipal Jwt jwt,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return coaching.listClients(userId(jwt), PageRequest.of(page, size));
	}

	@GetMapping("/clients/{athleteId}")
	ClientService.ClientOverview client(@AuthenticationPrincipal Jwt jwt, @PathVariable Long athleteId) {
		return clients.overview(userId(jwt), athleteId);
	}

	@PostMapping("/relationships/{id}/end")
	RelationshipResponse end(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return coaching.end(userId(jwt), id);
	}

	private static Long userId(Jwt jwt) {
		return Long.valueOf(jwt.getSubject());
	}

}
