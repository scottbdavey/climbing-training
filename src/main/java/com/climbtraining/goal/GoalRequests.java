package com.climbtraining.goal;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Request bodies for goals and events. In PATCH bodies an omitted field is left unchanged; optional fields
 * are {@link Optional} so that an explicit {@code null} ({@code Optional.empty()}) clears them.
 */
public final class GoalRequests {

	private GoalRequests() {
	}

	public record AdaptationTarget(@NotBlank String code, @NotNull @Min(1) @Max(3) Integer priority) {

	}

	public record CreateGoal(@NotBlank @Size(max = 200) String title, @Size(max = 4000) String description,
			ClimbingDiscipline discipline, Long targetGradeId, LocalDate targetDate,
			@Valid @Size(max = 12) List<AdaptationTarget> adaptations) {

	}

	/** A class rather than a record: Jackson fills absent record components with {@code Optional.empty()}. */
	public static final class UpdateGoal {

		@JsonProperty
		@Size(min = 1, max = 200)
		@Pattern(regexp = ".*\\S.*")
		private String title;

		@JsonProperty
		private Optional<@Size(max = 4000) String> description;

		@JsonProperty
		private Optional<ClimbingDiscipline> discipline;

		@JsonProperty
		private Optional<Long> targetGradeId;

		@JsonProperty
		private Optional<LocalDate> targetDate;

		@JsonProperty
		private GoalStatus status;

		@JsonProperty
		@Valid
		@Size(max = 12)
		private List<AdaptationTarget> adaptations;

		public String title() {
			return title;
		}

		public Optional<String> description() {
			return description;
		}

		public Optional<ClimbingDiscipline> discipline() {
			return discipline;
		}

		public Optional<Long> targetGradeId() {
			return targetGradeId;
		}

		public Optional<LocalDate> targetDate() {
			return targetDate;
		}

		public GoalStatus status() {
			return status;
		}

		public List<AdaptationTarget> adaptations() {
			return adaptations;
		}

	}

	public record CreateEvent(@NotBlank @Size(max = 200) String name, @NotNull TrainingEventType type,
			@Size(max = 200) String location, @NotNull LocalDate startDate, @NotNull LocalDate endDate) {

	}

	/** A class rather than a record so an omitted {@code location} can be told apart from {@code null}. */
	public static final class UpdateEvent {

		@JsonProperty
		@Size(min = 1, max = 200)
		@Pattern(regexp = ".*\\S.*")
		private String name;

		@JsonProperty
		private TrainingEventType type;

		@JsonProperty
		private Optional<@Size(max = 200) String> location;

		@JsonProperty
		private LocalDate startDate;

		@JsonProperty
		private LocalDate endDate;

		public String name() {
			return name;
		}

		public TrainingEventType type() {
			return type;
		}

		public Optional<String> location() {
			return location;
		}

		public LocalDate startDate() {
			return startDate;
		}

		public LocalDate endDate() {
			return endDate;
		}

	}

}
