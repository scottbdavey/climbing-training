package com.climbtraining.gym;

import com.climbtraining.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** One colour of a gym's circuit, as a range on the boulder scale; analytics use the midpoint (SPEC §4.7). */
@Entity
@Table(name = "gym_circuit_grade")
public class GymCircuitGrade extends BaseEntity {

	record Spec(String colour, BigDecimal minNormalized, BigDecimal maxNormalized) {

	}

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "gym_id", nullable = false, updatable = false)
	private Gym gym;

	@Column(nullable = false, length = 40)
	private String colour;

	@Column(name = "min_normalized", nullable = false, precision = 5, scale = 2)
	private BigDecimal minNormalized;

	@Column(name = "max_normalized", nullable = false, precision = 5, scale = 2)
	private BigDecimal maxNormalized;

	@Column(name = "sort_order", nullable = false)
	private int sortOrder;

	protected GymCircuitGrade() {
	}

	GymCircuitGrade(Gym gym, Spec spec, int sortOrder) {
		this.gym = gym;
		this.colour = spec.colour();
		this.minNormalized = spec.minNormalized();
		this.maxNormalized = spec.maxNormalized();
		this.sortOrder = sortOrder;
	}

	Spec spec() {
		return new Spec(colour, minNormalized, maxNormalized);
	}

	public BigDecimal getMidpoint() {
		return minNormalized.add(maxNormalized).divide(BigDecimal.TWO, 2, RoundingMode.HALF_UP);
	}

	public String getColour() {
		return colour;
	}

	public BigDecimal getMinNormalized() {
		return minNormalized;
	}

	public BigDecimal getMaxNormalized() {
		return maxNormalized;
	}

}
