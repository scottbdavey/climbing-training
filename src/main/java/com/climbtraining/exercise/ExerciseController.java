package com.climbtraining.exercise;

import com.climbtraining.common.web.PageResponse;
import com.climbtraining.exercise.ExerciseRequests.AdaptationEntry;
import com.climbtraining.exercise.ExerciseRequests.BodyAreaEntry;
import com.climbtraining.exercise.ExerciseRequests.Instruction;
import com.climbtraining.exercise.ExerciseRequests.VariationEntry;
import com.climbtraining.exercise.ExerciseResponses.ExerciseDetail;
import com.climbtraining.exercise.ExerciseResponses.ExerciseSummary;
import com.climbtraining.exercise.ExerciseResponses.VideoResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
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

@RestController
@RequestMapping("/api/v1/exercises")
class ExerciseController {

	private final ExerciseService exercises;

	ExerciseController(ExerciseService exercises) {
		this.exercises = exercises;
	}

	@GetMapping
	PageResponse<ExerciseSummary> search(@AuthenticationPrincipal Jwt jwt,
			@RequestParam(required = false) ExerciseCategory category,
			@RequestParam(required = false) @Size(max = 100) String q,
			@RequestParam(required = false) String adaptation, @RequestParam(required = false) String equipment,
			@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return exercises.search(userId(jwt), new ExerciseService.SearchCriteria(category, q, adaptation, equipment),
				PageRequest.of(page, size));
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	ExerciseDetail create(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody ExerciseRequests.CreateExercise request) {
		return exercises.create(userId(jwt), request);
	}

	@GetMapping("/{id}")
	ExerciseDetail get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		return exercises.get(userId(jwt), id);
	}

	@PatchMapping("/{id}")
	ExerciseDetail update(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody ExerciseRequests.UpdateExercise request) {
		return exercises.update(userId(jwt), id, request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
		exercises.delete(userId(jwt), id);
	}

	@PutMapping("/{id}/instructions")
	ExerciseDetail instructions(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@RequestBody @Size(max = 30) List<@Valid Instruction> request) {
		return exercises.replaceInstructions(userId(jwt), id, request);
	}

	@PutMapping("/{id}/adaptations")
	ExerciseDetail adaptations(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@RequestBody @Size(max = 12) List<@Valid AdaptationEntry> request) {
		return exercises.replaceAdaptations(userId(jwt), id, request);
	}

	@PutMapping("/{id}/equipment")
	ExerciseDetail equipment(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody ExerciseRequests.EquipmentGroups request) {
		return exercises.replaceEquipment(userId(jwt), id, request);
	}

	@PutMapping("/{id}/variations")
	ExerciseDetail variations(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@RequestBody @Size(max = 20) List<@Valid VariationEntry> request) {
		return exercises.replaceVariations(userId(jwt), id, request);
	}

	@PutMapping("/{id}/body-areas")
	ExerciseDetail bodyAreas(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@RequestBody @Size(max = 12) List<@Valid BodyAreaEntry> request) {
		return exercises.replaceBodyAreas(userId(jwt), id, request);
	}

	@PostMapping("/{id}/videos")
	@ResponseStatus(HttpStatus.CREATED)
	VideoResponse addVideo(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
			@Valid @RequestBody ExerciseRequests.AddVideo request) {
		return exercises.addVideo(userId(jwt), id, request);
	}

	@DeleteMapping("/{id}/videos/{videoId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void removeVideo(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @PathVariable Long videoId) {
		exercises.removeVideo(userId(jwt), id, videoId);
	}

	private static Long userId(Jwt jwt) {
		return Long.valueOf(jwt.getSubject());
	}

}
