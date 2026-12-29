package com.climbtraining.exercise;

import com.climbtraining.reference.BodyArea;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** Request bodies for the exercise endpoints. */
public final class ExerciseRequests {

	private ExerciseRequests() {
	}

	public record CreateExercise(@NotBlank @Size(max = 200) String name, @Size(max = 4000) String description,
			@NotNull ExerciseCategory category, @Size(max = 9) Set<@NotNull ExerciseMetric> defaultMetrics) {

	}

	/** A class rather than a record so an omitted {@code description} can be told apart from {@code null}. */
	public static final class UpdateExercise {

		@JsonProperty
		@Size(min = 1, max = 200)
		@Pattern(regexp = ".*\\S.*")
		private String name;

		@JsonProperty
		private Optional<@Size(max = 4000) String> description;

		@JsonProperty
		private ExerciseCategory category;

		@JsonProperty
		@Size(max = 9)
		private Set<@NotNull ExerciseMetric> defaultMetrics;

		public String name() {
			return name;
		}

		public Optional<String> description() {
			return description;
		}

		public ExerciseCategory category() {
			return category;
		}

		public Set<ExerciseMetric> defaultMetrics() {
			return defaultMetrics;
		}

	}

	public record Instruction(@NotBlank @Size(max = 1000) String text, @Size(max = 300) String cue,
			@Size(max = 500) String safetyNote) {

	}

	public record AdaptationEntry(@NotBlank String code, @NotNull AdaptationEmphasis emphasis) {

	}

	public record VariationEntry(@NotNull Long exerciseId, @NotNull VariationRelation relation) {

	}

	public record BodyAreaEntry(@NotNull BodyArea bodyArea, @NotNull LoadLevel loadLevel) {

	}

	/** Each inner list is one requirement group of alternative equipment codes. */
	public record EquipmentGroups(@Valid @Size(max = 10) List<@NotEmpty @Size(max = 20) List<@NotBlank String>> groups) {

	}

	public record AddVideo(@NotBlank @Size(max = 2000) String url, @Size(max = 200) String title,
			@Min(0) @Max(86_400) Integer startSeconds, @Min(1) @Max(86_400) Integer endSeconds) {

	}

}
