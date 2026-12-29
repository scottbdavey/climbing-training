package com.climbtraining.actual;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.exercise.Exercise;
import com.climbtraining.plan.ExercisePrescription;
import com.climbtraining.plan.PlannedSession;
import com.climbtraining.plan.PrescriptionSet;
import com.climbtraining.reference.Equipment;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * An exercise the athlete did, optionally fulfilling a prescription. When the exercise differs from the
 * prescribed one it is a substitution, and {@code substitutedFor} records the original (SPEC §4.5).
 */
@Entity
@Table(name = "actual_exercise")
public class ActualExercise extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "actual_session_id", nullable = false, updatable = false)
	private ActualSession actualSession;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "exercise_id", nullable = false, updatable = false)
	private Exercise exercise;

	@Column(nullable = false)
	private int sequence;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "prescription_id")
	private ExercisePrescription prescription;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "substituted_for_exercise_id")
	private Exercise substitutedFor;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "implement_equipment_id")
	private Equipment implement;

	@Column(length = 2000)
	private String notes;

	@OneToMany(mappedBy = "actualExercise", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("setNumber")
	private List<ActualSet> sets = new ArrayList<>();

	protected ActualExercise() {
	}

	ActualExercise(ActualSession actualSession, Exercise exercise, int sequence, ExercisePrescription prescription) {
		this.actualSession = actualSession;
		this.exercise = exercise;
		this.sequence = sequence;
		this.prescription = prescription;
		this.substitutedFor = prescription == null
				|| Objects.equals(prescription.getExercise().getId(), exercise.getId()) ? null
						: prescription.getExercise();
	}

	/** Replaces the sets, numbering them from 1 in the given order. */
	void replaceSets(Collection<SetSpec> specs) {
		sets.clear();
		int number = 1;
		for (SetSpec spec : specs) {
			sets.add(new ActualSet(this, number++, spec));
		}
	}

	record SetSpec(Performance performance, PrescriptionSet prescriptionSet,
			Integer restAfterSeconds, boolean completed, String failureNote) {

	}

	/** Drops the link to {@code session}'s prescription (it was unlinked); the logged values stay. */
	boolean detachFrom(PlannedSession session) {
		if (prescription == null || !Objects.equals(prescription.getSession().getId(), session.getId())) {
			return false;
		}
		prescription = null;
		substitutedFor = null;
		sets.forEach(ActualSet::detach);
		return true;
	}

	public ActualSession getActualSession() {
		return actualSession;
	}

	public Exercise getExercise() {
		return exercise;
	}

	public int getSequence() {
		return sequence;
	}

	void setSequence(int sequence) {
		this.sequence = sequence;
	}

	public ExercisePrescription getPrescription() {
		return prescription;
	}

	public Exercise getSubstitutedFor() {
		return substitutedFor;
	}

	public Equipment getImplement() {
		return implement;
	}

	void setImplement(Equipment implement) {
		this.implement = implement;
	}

	public String getNotes() {
		return notes;
	}

	void setNotes(String notes) {
		this.notes = notes;
	}

	public List<ActualSet> getSets() {
		return sets;
	}

}
