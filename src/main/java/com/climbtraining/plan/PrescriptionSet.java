package com.climbtraining.plan;

import com.climbtraining.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** One prescribed set. Actual sets link here to compute compliance (SPEC §4.5). */
@Entity
@Table(name = "prescription_set")
public class PrescriptionSet extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "prescription_id", nullable = false, updatable = false)
	private ExercisePrescription prescription;

	@Column(name = "set_number", nullable = false)
	private short setNumber;

	@Embedded
	private Dose dose = Dose.EMPTY;

	@Column(name = "rest_after_s")
	private Integer restAfterSeconds;

	protected PrescriptionSet() {
	}

	PrescriptionSet(ExercisePrescription prescription, int setNumber, Dose dose, Integer restAfterSeconds) {
		this.prescription = prescription;
		this.setNumber = (short) setNumber;
		this.dose = dose;
		this.restAfterSeconds = restAfterSeconds;
	}

	public ExercisePrescription getPrescription() {
		return prescription;
	}

	public int getSetNumber() {
		return setNumber;
	}

	public Dose getDose() {
		return dose == null ? Dose.EMPTY : dose;
	}

	public Integer getRestAfterSeconds() {
		return restAfterSeconds;
	}

}
