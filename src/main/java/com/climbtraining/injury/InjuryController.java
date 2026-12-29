package com.climbtraining.injury;

import com.climbtraining.injury.InjuryResponses.InjuryResponse;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in athlete's injuries (SPEC §4.10). */
@RestController
@RequestMapping("/api/v1/me/injuries")
class InjuryController {

	private final InjuryService injuries;

	InjuryController(InjuryService injuries) {
		this.injuries = injuries;
	}

	@GetMapping
	List<InjuryResponse> list(@AuthenticationPrincipal Jwt jwt) {
		return injuries.list(userId(jwt));
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	InjuryResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody InjuryRequests.CreateInjury request) {
		return injuries.create(userId(jwt), request);
	}

	@GetMapping("/{id}")
	InjuryResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return injuries.get(userId(jwt), id);
	}

	@PatchMapping("/{id}")
	InjuryResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody InjuryRequests.UpdateInjury request) {
		return injuries.update(userId(jwt), id, request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		injuries.delete(userId(jwt), id);
	}

	@PutMapping("/{id}/visibility")
	InjuryResponse visibility(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody InjuryRequests.Visibility request) {
		return injuries.setVisibility(userId(jwt), id, request);
	}

	private static Long userId(Jwt jwt) {
		return Long.valueOf(jwt.getSubject());
	}

}
