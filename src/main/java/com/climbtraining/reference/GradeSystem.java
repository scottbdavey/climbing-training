package com.climbtraining.reference;

import com.climbtraining.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "grade_system")
public class GradeSystem extends BaseEntity {

	@Column(nullable = false, length = 24)
	private String code;

	@Column(nullable = false, length = 100)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(name = "discipline", nullable = false, length = 16)
	private GradeScale scale;

	protected GradeSystem() {
	}

	public String getCode() {
		return code;
	}

	public String getName() {
		return name;
	}

	public GradeScale getScale() {
		return scale;
	}

}
