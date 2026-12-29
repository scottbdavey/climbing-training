package com.climbtraining.actual;

import com.climbtraining.plan.GripType;
import com.climbtraining.plan.LoadType;
import com.climbtraining.climbing.ClimbDiscipline;
import com.climbtraining.climbing.ClimbRequests;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Request bodies for actual sessions. PATCH bodies are classes so an omitted field (unchanged) can be told
 * apart from an explicit {@code null} (cleared).
 */
public final class ActualRequests {

	private ActualRequests() {
	}

	/** {@code timezone} defaults to the athlete's current zone. */
	public record CreateActualSession(@NotNull Instant startedAt, Instant endedAt, String timezone,
			@NotNull LocationType locationType, Long gymId, @Size(max = 200) String locationText,
			@Min(1) @Max(10) Integer sessionRpe, @Min(1) @Max(5) Integer felt, @Size(max = 4000) String notes) {

	}

	public static final class UpdateActualSession {

		/** The version the change is based on; omit to skip the check. */
		@JsonProperty
		private Integer version;

		public Integer version() {
			return version;
		}

		@JsonProperty
		private Instant startedAt;

		@JsonProperty
		private Optional<Instant> endedAt;

		@JsonProperty
		private String timezone;

		@JsonProperty
		private LocationType locationType;

		@JsonProperty
		private Optional<@Size(max = 200) String> locationText;

		@JsonProperty
		private Optional<Long> gymId;

		@JsonProperty
		private Optional<@Min(1) @Max(10) Integer> sessionRpe;

		@JsonProperty
		private Optional<@Min(1) @Max(5) Integer> felt;

		@JsonProperty
		private Optional<@Size(max = 4000) String> notes;

		public Instant startedAt() {
			return startedAt;
		}

		public Optional<Instant> endedAt() {
			return endedAt;
		}

		public String timezone() {
			return timezone;
		}

		public LocationType locationType() {
			return locationType;
		}

		public Optional<String> locationText() {
			return locationText;
		}

		public Optional<Long> gymId() {
			return gymId;
		}

		public Optional<Integer> sessionRpe() {
			return sessionRpe;
		}

		public Optional<Integer> felt() {
			return felt;
		}

		public Optional<String> notes() {
			return notes;
		}

	}

	public record CreateLink(@NotNull Long scheduledSessionId) {

	}

	/**
	 * {@code prescriptionId} is the prescription this exercise fulfils; it must belong to a session linked to
	 * this actual session. A different exercise than prescribed is recorded as a substitution.
	 */
	public record CreateActualExercise(@NotNull Long exerciseId, Long prescriptionId, String implement,
			@Size(max = 2000) String notes, @Valid @Size(max = 50) List<ActualSetRequest> sets) {

	}

	public static final class UpdateActualExercise {

		@JsonProperty
		private Optional<String> implement;

		@JsonProperty
		private Optional<@Size(max = 2000) String> notes;

		public Optional<String> implement() {
			return implement;
		}

		public Optional<String> notes() {
			return notes;
		}

	}

	/** {@code prescriptionSetId} is the prescribed set this fulfils; omit it for an extra set. */
	public record ActualSetRequest(@NotNull @Valid PerformanceRequest performance, Long prescriptionSetId,
			@Min(0) @Max(3600) Integer restAfterSeconds, Boolean completed, @Size(max = 500) String failureNote) {

	}

	public record PerformanceRequest(@Min(0) @Max(1000) Integer reps, LoadType loadType,
			@DecimalMin("0") @DecimalMax("500") BigDecimal loadValue, @Min(1) @Max(86_400) Integer durationSeconds,
			@Pattern(regexp = "[0-9X]-[0-9X]-[0-9X]-[0-9X]") String tempo,
			@Min(1) @Max(3600) Integer timeUnderTensionSeconds, @Min(1) @Max(100) Integer edgeMm, GripType gripType,
			@DecimalMin("1") @DecimalMax("10") BigDecimal rpe) {

		@JsonIgnore
		@AssertTrue(message = "loadValue must be given for this loadType, and omitted for BODYWEIGHT")
		public boolean isLoadConsistent() {
			return LoadType.isConsistent(loadType, loadValue);
		}

		Performance toPerformance() {
			return new Performance(reps, loadType, loadValue, durationSeconds, tempo, timeUnderTensionSeconds, edgeMm,
					gripType, rpe);
		}

	}

	/** Creates or replaces the session's climbing details; attempts are added separately. */
	public record UpsertClimbing(ClimbDiscipline disciplineFocus, @Size(max = 4000) String notes) {

	}

	/** Name an existing climb with {@code climbId}, or describe a new one in {@code climb}: exactly one. */
	public record CreateAttempt(Long climbId, @Valid ClimbRequests.CreateClimb climb, @NotNull AttemptStyle style,
			@NotNull AttemptResult result, @Min(0) @Max(100) Integer highpointPct,
			@Min(0) @Max(3600) Integer restBeforeSeconds, @DecimalMin("1") @DecimalMax("10") BigDecimal rpe,
			@Size(max = 2000) String notes) {

		@JsonIgnore
		@AssertTrue(message = "Give either climbId or climb, not both")
		public boolean isClimbGivenOnce() {
			return (climbId == null) != (climb == null);
		}

	}

	public static final class UpdateAttempt {

		@JsonProperty
		private AttemptStyle style;

		@JsonProperty
		private AttemptResult result;

		@JsonProperty
		private Optional<@Min(0) @Max(100) Integer> highpointPct;

		@JsonProperty
		private Optional<@Min(0) @Max(3600) Integer> restBeforeSeconds;

		@JsonProperty
		private Optional<@DecimalMin("1") @DecimalMax("10") BigDecimal> rpe;

		@JsonProperty
		private Optional<@Size(max = 2000) String> notes;

		public AttemptStyle style() {
			return style;
		}

		public AttemptResult result() {
			return result;
		}

		public Optional<Integer> highpointPct() {
			return highpointPct;
		}

		public Optional<Integer> restBeforeSeconds() {
			return restBeforeSeconds;
		}

		public Optional<BigDecimal> rpe() {
			return rpe;
		}

		public Optional<String> notes() {
			return notes;
		}

	}

}
