package com.climbtraining.coaching;

import com.climbtraining.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Lookup row (FINGER_STRENGTH, BOULDERING, …) seeded by migration. */
@Entity
@Table(name = "coach_speciality")
public class CoachSpeciality extends BaseEntity {

	@Column(nullable = false, length = 48)
	private String code;

	@Column(nullable = false, length = 100)
	private String name;

	protected CoachSpeciality() {
	}

	public String getCode() {
		return code;
	}

	public String getName() {
		return name;
	}

}
