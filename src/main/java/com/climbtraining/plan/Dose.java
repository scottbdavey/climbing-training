package com.climbtraining.plan;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.math.BigDecimal;

/**
 * The per-set training dose, shared by a prescription's defaults and each prescribed set. Loads are stored
 * in canonical units (kg, percent) and seconds; percentages resolve at read time (SPEC §7.2).
 */
@Embeddable
public record Dose(@Column(name = "reps") Integer reps,
		@Enumerated(EnumType.STRING) @Column(name = "load_type", length = 24) LoadType loadType,
		@Column(name = "load_value", precision = 6, scale = 2) BigDecimal loadValue,
		@Column(name = "duration_s") Integer durationSeconds, @Column(name = "tempo", length = 16) String tempo,
		@Column(name = "tut_s") Integer timeUnderTensionSeconds, @Column(name = "edge_mm") Integer edgeMm,
		@Enumerated(EnumType.STRING) @Column(name = "grip_type", length = 24) GripType gripType,
		@Column(name = "target_rpe", precision = 3, scale = 1) BigDecimal targetRpe) {

	public static final Dose EMPTY = new Dose(null, null, null, null, null, null, null, null, null);

}
