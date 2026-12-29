package com.climbtraining.reference;

import com.climbtraining.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Global equipment lookup (HANGBOARD, LIFTING_EDGE, …) used by exercises, users and gyms (SPEC §4.8). */
@Entity
@Table(name = "equipment")
public class Equipment extends BaseEntity {

	@Column(nullable = false, length = 48)
	private String code;

	@Column(nullable = false, length = 100)
	private String name;

	protected Equipment() {
	}

	public String getCode() {
		return code;
	}

	public String getName() {
		return name;
	}

}
