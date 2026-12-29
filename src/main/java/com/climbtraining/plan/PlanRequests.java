package com.climbtraining.plan;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

/**
 * Request bodies for plans, phases, weeks, sessions and prescriptions. PATCH bodies are classes so an
 * omitted field (unchanged) can be told apart from an explicit {@code null} (cleared).
 */
public final class PlanRequests {

	private PlanRequests() {
	}

	public record AdaptationTarget(@NotBlank String code, @NotNull @Min(1) @Max(3) Integer priority) {

	}

	public record CreatePlan(@NotBlank @Size(max = 200) String name, @Size(max = 4000) String description,
			Long goalId, Long eventId, PlanStatus status) {

	}

	public static final class UpdatePlan {

		/** The version the change is based on; omit to skip the check. */
		@JsonProperty
		private Integer version;

		public Integer version() {
			return version;
		}

		@JsonProperty
		@Size(min = 1, max = 200)
		@Pattern(regexp = ".*\\S.*")
		private String name;

		@JsonProperty
		private Optional<@Size(max = 4000) String> description;

		@JsonProperty
		private Optional<Long> goalId;

		@JsonProperty
		private Optional<Long> eventId;

		@JsonProperty
		private PlanStatus status;

		public String name() {
			return name;
		}

		public Optional<String> description() {
			return description;
		}

		public Optional<Long> goalId() {
			return goalId;
		}

		public Optional<Long> eventId() {
			return eventId;
		}

		public PlanStatus status() {
			return status;
		}

	}

	/** {@code time} keeps the session's current time when omitted; {@code version} guards concurrent moves. */
	public record MoveSession(@NotNull LocalDate date, LocalTime time, Integer version) {

	}

	public record CreatePhase(@NotNull PhaseType type, @NotBlank @Size(max = 200) String name,
			@Size(max = 4000) String notes, @Valid @Size(max = 12) List<AdaptationTarget> focusAdaptations) {

	}

	public static final class UpdatePhase {

		@JsonProperty
		private PhaseType type;

		@JsonProperty
		@Size(min = 1, max = 200)
		@Pattern(regexp = ".*\\S.*")
		private String name;

		@JsonProperty
		private Optional<@Size(max = 4000) String> notes;

		@JsonProperty
		@Valid
		@Size(max = 12)
		private List<AdaptationTarget> focusAdaptations;

		public PhaseType type() {
			return type;
		}

		public String name() {
			return name;
		}

		public Optional<String> notes() {
			return notes;
		}

		public List<AdaptationTarget> focusAdaptations() {
			return focusAdaptations;
		}

	}

	/** 1-based position among the plan's phases. */
	public record ReorderPhase(@NotNull @Min(1) Integer position) {

	}

	public record CreateWeek(@NotNull LocalDate startDate, @Size(max = 200) String intent,
			@Size(max = 4000) String notes) {

	}

	public static final class UpdateWeek {

		@JsonProperty
		private LocalDate startDate;

		@JsonProperty
		private Optional<@Size(max = 200) String> intent;

		@JsonProperty
		private Optional<@Size(max = 4000) String> notes;

		public LocalDate startDate() {
			return startDate;
		}

		public Optional<String> intent() {
			return intent;
		}

		public Optional<String> notes() {
			return notes;
		}

	}

	public record CreateSession(@NotBlank @Size(max = 200) String title, @NotNull SessionType sessionType,
			@NotNull @Min(0) @Max(6) Integer dayOffset, LocalTime scheduledTime,
			@Min(1) @Max(1440) Integer estimatedDurationMin, @Min(1) @Max(10) Integer intensity,
			@Size(max = 4000) String coachNotes) {

	}

	/** Changing the day is a move and goes through the schedule endpoints. */
	public static final class UpdateSession {

		/** The version the change is based on; omit to skip the check. */
		@JsonProperty
		private Integer version;

		public Integer version() {
			return version;
		}

		@JsonProperty
		@Size(min = 1, max = 200)
		@Pattern(regexp = ".*\\S.*")
		private String title;

		@JsonProperty
		private SessionType sessionType;

		@JsonProperty
		private Optional<@Min(1) @Max(1440) Integer> estimatedDurationMin;

		@JsonProperty
		private Optional<@Min(1) @Max(10) Integer> intensity;

		@JsonProperty
		private Optional<@Size(max = 4000) String> coachNotes;

		public String title() {
			return title;
		}

		public SessionType sessionType() {
			return sessionType;
		}

		public Optional<Integer> estimatedDurationMin() {
			return estimatedDurationMin;
		}

		public Optional<Integer> intensity() {
			return intensity;
		}

		public Optional<String> coachNotes() {
			return coachNotes;
		}

	}

	/**
	 * A training dose. {@code loadValue} is required for every load type except BODYWEIGHT (where it must be
	 * absent): kilograms for ADDED_KG/ASSISTED_KG, a percentage for PERCENT_*, and 1–10 for RPE.
	 */
	public record DoseRequest(@Min(1) @Max(1000) Integer reps, LoadType loadType,
			@DecimalMin("0") @DecimalMax("500") BigDecimal loadValue, @Min(1) @Max(86_400) Integer durationSeconds,
			@Pattern(regexp = "[0-9X]-[0-9X]-[0-9X]-[0-9X]") String tempo,
			@Min(1) @Max(3600) Integer timeUnderTensionSeconds, @Min(1) @Max(100) Integer edgeMm, GripType gripType,
			@DecimalMin("1") @DecimalMax("10") BigDecimal targetRpe) {

		@JsonIgnore
		@AssertTrue(message = "loadValue must be given for this loadType, and omitted for BODYWEIGHT")
		public boolean isLoadConsistent() {
			return LoadType.isConsistent(loadType, loadValue);
		}

		Dose toDose() {
			return new Dose(reps, loadType, loadValue, durationSeconds, tempo, timeUnderTensionSeconds, edgeMm,
					gripType, targetRpe);
		}

		static Dose toDose(DoseRequest request) {
			return request == null ? Dose.EMPTY : request.toDose();
		}

	}

	/**
	 * With {@code sets}, that many sets are generated from {@code defaults}; replace them later with
	 * {@code PUT /prescriptions/{id}/sets} for pyramids or drop sets.
	 */
	public record CreatePrescription(@NotNull Long exerciseId, String implement, @Size(max = 2000) String notes,
			@Min(1) @Max(20) Integer sets, @Valid DoseRequest defaults,
			@Min(0) @Max(3600) Integer restBetweenRepsSeconds, @Min(0) @Max(3600) Integer restBetweenSetsSeconds,
			Long targetGradeId) {

	}

	/** Updating defaults doesn't rewrite existing sets. */
	public static final class UpdatePrescription {

		@JsonProperty
		private Optional<String> implement;

		@JsonProperty
		private Optional<@Size(max = 2000) String> notes;

		@JsonProperty
		@Valid
		private DoseRequest defaults;

		@JsonProperty
		private Optional<@Min(0) @Max(3600) Integer> restBetweenRepsSeconds;

		@JsonProperty
		private Optional<@Min(0) @Max(3600) Integer> restBetweenSetsSeconds;

		@JsonProperty
		private Optional<Long> targetGradeId;

		public Optional<String> implement() {
			return implement;
		}

		public Optional<String> notes() {
			return notes;
		}

		public DoseRequest defaults() {
			return defaults;
		}

		public Optional<Integer> restBetweenRepsSeconds() {
			return restBetweenRepsSeconds;
		}

		public Optional<Integer> restBetweenSetsSeconds() {
			return restBetweenSetsSeconds;
		}

		public Optional<Long> targetGradeId() {
			return targetGradeId;
		}

	}

	public record SetRequest(@NotNull @Valid DoseRequest dose, @Min(0) @Max(3600) Integer restAfterSeconds) {

	}

}
