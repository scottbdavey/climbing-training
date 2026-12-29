package com.climbtraining.actual;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.plan.PrescriptionSet;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** One logged set. {@code prescriptionSet} is the set it fulfils; null means an extra, unplanned set. */
@Entity
@Table(name = "actual_set")
public class ActualSet extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "actual_exercise_id", nullable = false, updatable = false)
	private ActualExercise actualExercise;

	@Column(name = "set_number", nullable = false)
	private short setNumber;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "prescription_set_id")
	private PrescriptionSet prescriptionSet;

	@Embedded
	private Performance performance = Performance.EMPTY;

	@Column(name = "rest_after_s")
	private Integer restAfterSeconds;

	@Column(nullable = false)
	private boolean completed = true;

	@Column(name = "failure_note", length = 500)
	private String failureNote;

	protected ActualSet() {
	}

	ActualSet(ActualExercise actualExercise, int setNumber, ActualExercise.SetSpec spec) {
		this.actualExercise = actualExercise;
		this.setNumber = (short) setNumber;
		this.performance = spec.performance();
		this.prescriptionSet = spec.prescriptionSet();
		this.restAfterSeconds = spec.restAfterSeconds();
		this.completed = spec.completed();
		this.failureNote = spec.failureNote();
	}

	void detach() {
		prescriptionSet = null;
	}

	public ActualExercise getActualExercise() {
		return actualExercise;
	}

	public int getSetNumber() {
		return setNumber;
	}

	public PrescriptionSet getPrescriptionSet() {
		return prescriptionSet;
	}

	public Performance getPerformance() {
		return performance == null ? Performance.EMPTY : performance;
	}

	public Integer getRestAfterSeconds() {
		return restAfterSeconds;
	}

	public boolean isCompleted() {
		return completed;
	}

	public String getFailureNote() {
		return failureNote;
	}

}
