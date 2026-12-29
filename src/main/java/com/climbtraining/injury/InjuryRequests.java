package com.climbtraining.injury;

import com.climbtraining.reference.BodyArea;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public final class InjuryRequests {

	private InjuryRequests() {
	}

	/**
	 * {@code healthDataConsent} must be true the first time the user records an injury (SPEC §7.3).
	 * {@code coachIds} applies only with {@code SELECTED_COACHES}.
	 */
	public record CreateInjury(@NotNull BodyArea bodyArea, @NotNull InjurySide side,
			@NotNull @Min(1) @Max(5) Integer severity, InjuryStatus status, @NotNull LocalDate onsetDate,
			LocalDate resolvedDate, @Size(max = 4000) String notes, InjuryVisibility visibility,
			@Size(max = 50) List<Long> coachIds, Boolean healthDataConsent) {

	}

	/** Partial update; visibility changes go through {@code PUT …/visibility}. */
	public static final class UpdateInjury {

		@JsonProperty
		private BodyArea bodyArea;

		@JsonProperty
		private InjurySide side;

		@JsonProperty
		@Min(1)
		@Max(5)
		private Integer severity;

		@JsonProperty
		private InjuryStatus status;

		@JsonProperty
		private LocalDate onsetDate;

		@JsonProperty
		private Optional<LocalDate> resolvedDate;

		@JsonProperty
		private Optional<@Size(max = 4000) String> notes;

		public BodyArea bodyArea() {
			return bodyArea;
		}

		public InjurySide side() {
			return side;
		}

		public Integer severity() {
			return severity;
		}

		public InjuryStatus status() {
			return status;
		}

		public LocalDate onsetDate() {
			return onsetDate;
		}

		public Optional<LocalDate> resolvedDate() {
			return resolvedDate;
		}

		public Optional<String> notes() {
			return notes;
		}

	}

	public record Visibility(@NotNull InjuryVisibility visibility, @Size(max = 50) List<Long> coachIds) {

	}

}
