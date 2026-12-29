package com.climbtraining.plan;

import com.climbtraining.plan.PlanResponses.ScheduleEntry;
import com.climbtraining.plan.PlanResponses.ScheduleResponse;
import jakarta.validation.Valid;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The athlete's calendar and moving/skipping scheduled sessions (SPEC §4.4). */
@RestController
@RequestMapping("/api/v1")
class ScheduleController {

	private final ScheduleService schedule;

	ScheduleController(ScheduleService schedule) {
		this.schedule = schedule;
	}

	@GetMapping("/athletes/{athleteId}/schedule")
	ScheduleResponse calendar(@AuthenticationPrincipal Jwt jwt, @PathVariable Long athleteId,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
		return schedule.calendar(userId(jwt), athleteId, from, to);
	}

	@PostMapping("/scheduled-sessions/{id}/move")
	ScheduleEntry move(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody PlanRequests.MoveSession request) {
		return schedule.move(userId(jwt), id, request);
	}

	@PostMapping("/scheduled-sessions/{id}/skip")
	ScheduleEntry skip(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return schedule.skip(userId(jwt), id);
	}

	private static Long userId(Jwt jwt) {
		return Long.valueOf(jwt.getSubject());
	}

}
