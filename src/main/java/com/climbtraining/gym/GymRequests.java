package com.climbtraining.gym;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public final class GymRequests {

	private GymRequests() {
	}

	public record CreateGym(@NotBlank @Size(max = 200) String name, @NotBlank @Size(max = 100) String city,
			@NotBlank @Size(max = 100) String country) {

	}

	/** Omitted fields are unchanged; given ones must not be blank. */
	public record UpdateGym(@Size(min = 1, max = 200) @Pattern(regexp = ".*\\S.*") String name,
			@Size(min = 1, max = 100) @Pattern(regexp = ".*\\S.*") String city,
			@Size(min = 1, max = 100) @Pattern(regexp = ".*\\S.*") String country) {

	}

	/** Adding equipment the gym already lists just updates its notes. */
	public record AddGymEquipment(@NotBlank String equipment, @Size(max = 500) String notes) {

	}

	/** A colour's range on the boulder scale, e.g. green = 2–4 (V2–V4). */
	public record CircuitGrade(@NotBlank @Size(max = 40) String colour, @NotNull BigDecimal minNormalized,
			@NotNull BigDecimal maxNormalized) {

	}

	public record CircuitGrades(@NotNull @Size(max = 30) List<@Valid CircuitGrade> grades) {

	}

	public record AddMyGym(@NotNull Long gymId, Boolean primary) {

	}

	public record AddMyEquipment(@NotBlank String equipment, @NotNull EquipmentLocation location,
			@Size(max = 500) String notes) {

	}

}
