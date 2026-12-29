package com.climbtraining.performance;

import com.climbtraining.plan.GripType;
import com.climbtraining.plan.LoadType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

public final class PerformanceRequests {

	private PerformanceRequests() {
	}

	/**
	 * Result: {@code loadType} is ADDED_KG, ASSISTED_KG (with {@code loadValue}) or BODYWEIGHT (without).
	 * {@code bodyWeightKgAtTest} defaults to the athlete's current body weight.
	 */
	public record CreateTest(@NotNull Long exerciseId, @NotNull LocalDate testedOn, @Min(1) @Max(100) Integer edgeMm,
			GripType gripType, @Min(1) @Max(86_400) Integer durationSeconds, @Min(1) @Max(1000) Integer reps,
			@NotNull LoadType loadType, @DecimalMin("0") @DecimalMax("500") BigDecimal loadValue,
			@DecimalMin("20") @DecimalMax("300") BigDecimal bodyWeightKgAtTest, @Size(max = 2000) String notes,
			Long actualSessionId) {

		@JsonIgnore
		@AssertTrue(message = "loadType must be ADDED_KG or ASSISTED_KG with a loadValue, or BODYWEIGHT without one")
		public boolean isLoadValid() {
			return validLoad(loadType, loadValue);
		}

	}

	/** Partial update; {@code loadType} and {@code loadValue} change together. */
	public static final class UpdateTest {

		@JsonProperty
		private LocalDate testedOn;

		@JsonProperty
		private Optional<@Min(1) @Max(100) Integer> edgeMm;

		@JsonProperty
		private Optional<GripType> gripType;

		@JsonProperty
		private Optional<@Min(1) @Max(86_400) Integer> durationSeconds;

		@JsonProperty
		private Optional<@Min(1) @Max(1000) Integer> reps;

		@JsonProperty
		private LoadType loadType;

		@JsonProperty
		@DecimalMin("0")
		@DecimalMax("500")
		private BigDecimal loadValue;

		@JsonProperty
		private Optional<@Size(max = 2000) String> notes;

		@JsonIgnore
		@AssertTrue(message = "loadType must be ADDED_KG or ASSISTED_KG with a loadValue, or BODYWEIGHT without one")
		public boolean isLoadValid() {
			return loadType == null ? loadValue == null : validLoad(loadType, loadValue);
		}

		public LocalDate testedOn() {
			return testedOn;
		}

		public Optional<Integer> edgeMm() {
			return edgeMm;
		}

		public Optional<GripType> gripType() {
			return gripType;
		}

		public Optional<Integer> durationSeconds() {
			return durationSeconds;
		}

		public Optional<Integer> reps() {
			return reps;
		}

		public LoadType loadType() {
			return loadType;
		}

		public BigDecimal loadValue() {
			return loadValue;
		}

		public Optional<String> notes() {
			return notes;
		}

	}

	static boolean validLoad(LoadType type, BigDecimal value) {
		return switch (type) {
			case ADDED_KG, ASSISTED_KG -> value != null;
			case BODYWEIGHT -> value == null;
			default -> false;
		};
	}

}
