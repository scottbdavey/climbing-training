package com.climbtraining.goal;

import com.climbtraining.common.web.PageResponse;
import com.climbtraining.goal.GoalResponses.EventResponse;
import com.climbtraining.goal.GoalResponses.GoalResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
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

@RestController
@RequestMapping("/api/v1/me")
class GoalController {

	private final GoalService goals;

	private final TrainingEventService events;

	GoalController(GoalService goals, TrainingEventService events) {
		this.goals = goals;
		this.events = events;
	}

	@GetMapping("/goals")
	PageResponse<GoalResponse> listGoals(@AuthenticationPrincipal Jwt jwt,
			@RequestParam(required = false) GoalStatus status, @RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return goals.list(userId(jwt), status, PageRequest.of(page, size));
	}

	@PostMapping("/goals")
	@ResponseStatus(HttpStatus.CREATED)
	GoalResponse createGoal(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody GoalRequests.CreateGoal request) {
		return goals.create(userId(jwt), request);
	}

	@GetMapping("/goals/{id}")
	GoalResponse getGoal(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return goals.get(userId(jwt), id);
	}

	@PatchMapping("/goals/{id}")
	GoalResponse updateGoal(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody GoalRequests.UpdateGoal request) {
		return goals.update(userId(jwt), id, request);
	}

	@DeleteMapping("/goals/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteGoal(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		goals.delete(userId(jwt), id);
	}

	@GetMapping("/events")
	PageResponse<EventResponse> listEvents(@AuthenticationPrincipal Jwt jwt,
			@RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return events.list(userId(jwt), from, to, PageRequest.of(page, size));
	}

	@PostMapping("/events")
	@ResponseStatus(HttpStatus.CREATED)
	EventResponse createEvent(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody GoalRequests.CreateEvent request) {
		return events.create(userId(jwt), request);
	}

	@GetMapping("/events/{id}")
	EventResponse getEvent(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return events.get(userId(jwt), id);
	}

	@PatchMapping("/events/{id}")
	EventResponse updateEvent(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody GoalRequests.UpdateEvent request) {
		return events.update(userId(jwt), id, request);
	}

	@DeleteMapping("/events/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void deleteEvent(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		events.delete(userId(jwt), id);
	}

	private static Long userId(Jwt jwt) {
		return Long.valueOf(jwt.getSubject());
	}

}
