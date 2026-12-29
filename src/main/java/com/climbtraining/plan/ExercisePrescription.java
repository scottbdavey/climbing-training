package com.climbtraining.plan;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.exercise.Exercise;
import com.climbtraining.reference.Equipment;
import com.climbtraining.reference.Grade;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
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

/**
 * An exercise within a planned session. {@code defaults} seed new sets; the sets themselves are the
 * prescription (supporting pyramids and drop sets).
 */
@Entity
@Table(name = "exercise_prescription")
public class ExercisePrescription extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "planned_session_id", nullable = false, updatable = false)
	private PlannedSession session;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "exercise_id", nullable = false, updatable = false)
	private Exercise exercise;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "implement_equipment_id")
	private Equipment implement;

	@Column(nullable = false)
	private int sequence;

	@Column(length = 2000)
	private String notes;

	@Column(name = "sets")
	private Short setCount;

	@Embedded
	private Dose defaults = Dose.EMPTY;

	@Column(name = "rest_between_reps_s")
	private Integer restBetweenRepsSeconds;

	@Column(name = "rest_between_sets_s")
	private Integer restBetweenSetsSeconds;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "target_grade_id")
	private Grade targetGrade;

	@OneToMany(mappedBy = "prescription", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("setNumber")
	private List<PrescriptionSet> sets = new ArrayList<>();

	protected ExercisePrescription() {
	}

	public ExercisePrescription(PlannedSession session, Exercise exercise, int sequence) {
		this.session = session;
		this.exercise = exercise;
		this.sequence = sequence;
	}

	/** Replaces the sets, numbering them from 1 in the given order. */
	public void replaceSets(Collection<SetSpec> specs) {
		sets.clear();
		int number = 1;
		for (SetSpec spec : specs) {
			sets.add(new PrescriptionSet(this, number++, spec.dose(), spec.restAfterSeconds()));
		}
	}

	public record SetSpec(Dose dose, Integer restAfterSeconds) {

	}

	public PlannedSession getSession() {
		return session;
	}

	public Exercise getExercise() {
		return exercise;
	}

	public Equipment getImplement() {
		return implement;
	}

	public void setImplement(Equipment implement) {
		this.implement = implement;
	}

	public int getSequence() {
		return sequence;
	}

	void setSequence(int sequence) {
		this.sequence = sequence;
	}

	public String getNotes() {
		return notes;
	}

	public void setNotes(String notes) {
		this.notes = notes;
	}

	public Integer getSetCount() {
		return setCount == null ? null : setCount.intValue();
	}

	public void setSetCount(Integer setCount) {
		this.setCount = setCount == null ? null : setCount.shortValue();
	}

	public Dose getDefaults() {
		return defaults == null ? Dose.EMPTY : defaults;
	}

	public void setDefaults(Dose defaults) {
		this.defaults = defaults;
	}

	public Integer getRestBetweenRepsSeconds() {
		return restBetweenRepsSeconds;
	}

	public void setRestBetweenRepsSeconds(Integer restBetweenRepsSeconds) {
		this.restBetweenRepsSeconds = restBetweenRepsSeconds;
	}

	public Integer getRestBetweenSetsSeconds() {
		return restBetweenSetsSeconds;
	}

	public void setRestBetweenSetsSeconds(Integer restBetweenSetsSeconds) {
		this.restBetweenSetsSeconds = restBetweenSetsSeconds;
	}

	public Grade getTargetGrade() {
		return targetGrade;
	}

	public void setTargetGrade(Grade targetGrade) {
		this.targetGrade = targetGrade;
	}

	public List<PrescriptionSet> getSets() {
		return sets;
	}

}
