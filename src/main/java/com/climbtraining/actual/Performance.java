package com.climbtraining.actual;

import com.climbtraining.plan.GripType;
import com.climbtraining.plan.LoadType;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.math.BigDecimal;

/**
 * What was actually done in one set: the logged counterpart of a prescription's dose, with the RPE the
 * athlete felt rather than a target. Canonical units as for prescriptions (SPEC §7.2).
 */
@Embeddable
public record Performance(@Column(name = "reps") Integer reps,
		@Enumerated(EnumType.STRING) @Column(name = "load_type", length = 24) LoadType loadType,
		@Column(name = "load_value", precision = 6, scale = 2) BigDecimal loadValue,
		@Column(name = "duration_s") Integer durationSeconds, @Column(name = "tempo", length = 16) String tempo,
		@Column(name = "tut_s") Integer timeUnderTensionSeconds, @Column(name = "edge_mm") Integer edgeMm,
		@Enumerated(EnumType.STRING) @Column(name = "grip_type", length = 24) GripType gripType,
		@Column(name = "rpe", precision = 3, scale = 1) BigDecimal rpe) {

	public static final Performance EMPTY = new Performance(null, null, null, null, null, null, null, null, null);

}
