package com.climbtraining.reference;

import com.climbtraining.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Training adaptation lookup (FINGER_STRENGTH, POWER, …), shared by goals and exercises (SPEC §4.8). */
@Entity
@Table(name = "adaptation")
public class Adaptation extends BaseEntity {

	@Column(nullable = false, length = 48)
	private String code;

	@Column(nullable = false, length = 100)
	private String name;

	protected Adaptation() {
	}

	public String getCode() {
		return code;
	}

	public String getName() {
		return name;
	}

}
