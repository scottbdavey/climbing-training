package com.climbtraining.gym;

import com.climbtraining.common.web.PageResponse;
import com.climbtraining.gym.GymResponses.AuditEntryResponse;
import com.climbtraining.gym.GymResponses.GymDetail;
import com.climbtraining.gym.GymResponses.GymSummary;
import com.climbtraining.gym.GymResponses.MyEquipment;
import com.climbtraining.gym.GymResponses.MyGym;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.data.domain.PageRequest;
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

/** Gyms, their equipment and circuits, the audit log and admin fixes; plus the user's gyms and kit (SPEC §4.9). */
@RestController
@RequestMapping("/api/v1")
class GymController {

	private final GymService gyms;

	private final MyGymService mine;

	GymController(GymService gyms, MyGymService mine) {
		this.gyms = gyms;
		this.mine = mine;
	}

	@GetMapping("/gyms")
	PageResponse<GymSummary> search(@RequestParam(required = false) String q,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return gyms.search(q, PageRequest.of(page, size));
	}

	@PostMapping("/gyms")
	@ResponseStatus(HttpStatus.CREATED)
	GymDetail create(@AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "false") boolean force,
			@Valid @RequestBody GymRequests.CreateGym request) {
		return gyms.create(userId(jwt), request, force);
	}

	@GetMapping("/gyms/{id}")
	GymDetail get(@PathVariable Long id) {
		return gyms.get(id);
	}

	@PatchMapping("/gyms/{id}")
	GymDetail update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody GymRequests.UpdateGym request) {
		return gyms.update(userId(jwt), id, request);
	}

	@PostMapping("/gyms/{id}/equipment")
	GymDetail addEquipment(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody GymRequests.AddGymEquipment request) {
		return gyms.addEquipment(userId(jwt), id, request);
	}

	@DeleteMapping("/gyms/{id}/equipment/{code}")
	GymDetail removeEquipment(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @PathVariable String code) {
		return gyms.removeEquipment(userId(jwt), id, code);
	}

	@PutMapping("/gyms/{id}/circuit-grades")
	GymDetail circuit(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody GymRequests.CircuitGrades request) {
		return gyms.replaceCircuit(userId(jwt), id, request);
	}

	@GetMapping("/gyms/{id}/audit")
	List<AuditEntryResponse> audit(@PathVariable Long id) {
		return gyms.audit(id);
	}

	@PostMapping("/admin/gyms/{id}/merge-into/{targetId}")
	GymDetail merge(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @PathVariable Long targetId) {
		return gyms.merge(userId(jwt), id, targetId);
	}

	@PostMapping("/admin/gyms/{id}/audit/{entryId}/revert")
	GymDetail revert(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @PathVariable Long entryId) {
		return gyms.revert(userId(jwt), id, entryId);
	}

	@GetMapping("/me/gyms")
	List<MyGym> myGyms(@AuthenticationPrincipal Jwt jwt) {
		return mine.gyms(userId(jwt));
	}

	@PostMapping("/me/gyms")
	List<MyGym> addMyGym(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody GymRequests.AddMyGym request) {
		return mine.addGym(userId(jwt), request);
	}

	@DeleteMapping("/me/gyms/{gymId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void removeMyGym(@AuthenticationPrincipal Jwt jwt, @PathVariable Long gymId) {
		mine.removeGym(userId(jwt), gymId);
	}

	@GetMapping("/me/equipment")
	List<MyEquipment> myEquipment(@AuthenticationPrincipal Jwt jwt) {
		return mine.equipment(userId(jwt));
	}

	@PostMapping("/me/equipment")
	@ResponseStatus(HttpStatus.CREATED)
	List<MyEquipment> addMyEquipment(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody GymRequests.AddMyEquipment request) {
		return mine.addEquipment(userId(jwt), request);
	}

	@DeleteMapping("/me/equipment/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void removeMyEquipment(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		mine.removeEquipment(userId(jwt), id);
	}

	private static Long userId(Jwt jwt) {
		return Long.valueOf(jwt.getSubject());
	}

}
