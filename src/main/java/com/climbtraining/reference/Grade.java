package com.climbtraining.reference;

import com.climbtraining.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** A grade as entered in its own system, plus its position on the discipline's normalized scale. */
@Entity
@Table(name = "grade")
public class Grade extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "grade_system_id", nullable = false)
	private GradeSystem system;

	@Column(nullable = false, length = 16)
	private String label;

	@Column(name = "sort_order", nullable = false)
	private int sortOrder;

	@Column(name = "normalized_difficulty", nullable = false, precision = 5, scale = 2)
	private BigDecimal normalizedDifficulty;

	protected Grade() {
	}

	public GradeSystem getSystem() {
		return system;
	}

	public String getLabel() {
		return label;
	}

	public int getSortOrder() {
		return sortOrder;
	}

	public BigDecimal getNormalizedDifficulty() {
		return normalizedDifficulty;
	}

}
