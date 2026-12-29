package com.climbtraining.climbing;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Optional;

/** PATCH bodies are classes so an omitted field (unchanged) differs from an explicit null (cleared). */
public final class ClimbRequests {

	private ClimbRequests() {
	}

	/** Board type and angle only for BOARD climbs; the grade's scale must suit the discipline. */
	public record CreateClimb(@Size(max = 200) String name, @NotNull ClimbDiscipline discipline,
			@NotNull Long gradeId, Long gymId, @Size(max = 200) String cragText, BoardType boardType,
			@Min(0) @Max(70) Integer boardAngleDeg, Boolean project) {

	}

	public static final class UpdateClimb {

		@JsonProperty
		private Optional<@Size(max = 200) String> name;

		@JsonProperty
		private ClimbDiscipline discipline;

		@JsonProperty
		private Long gradeId;

		@JsonProperty
		private Optional<@Size(max = 200) String> cragText;

		@JsonProperty
		private Optional<Long> gymId;

		@JsonProperty
		private Optional<BoardType> boardType;

		@JsonProperty
		private Optional<@Min(0) @Max(70) Integer> boardAngleDeg;

		@JsonProperty
		private Boolean project;

		@JsonProperty
		private Optional<Instant> sentAt;

		public Optional<String> name() {
			return name;
		}

		public ClimbDiscipline discipline() {
			return discipline;
		}

		public Long gradeId() {
			return gradeId;
		}

		public Optional<String> cragText() {
			return cragText;
		}

		public Optional<Long> gymId() {
			return gymId;
		}

		public Optional<BoardType> boardType() {
			return boardType;
		}

		public Optional<Integer> boardAngleDeg() {
			return boardAngleDeg;
		}

		public Boolean project() {
			return project;
		}

		public Optional<Instant> sentAt() {
			return sentAt;
		}

	}

}
