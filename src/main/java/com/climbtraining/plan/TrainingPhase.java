package com.climbtraining.plan;

import com.climbtraining.common.persistence.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

@Entity
@Table(name = "training_phase")
public class TrainingPhase extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "plan_id", nullable = false, updatable = false)
	private TrainingPlan plan;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 24)
	private PhaseType type;

	@Column(nullable = false, length = 200)
	private String name;

	@Column(nullable = false)
	private int sequence;

	@Column(length = 4000)
	private String notes;

	@ElementCollection
	@CollectionTable(name = "training_phase_adaptation", joinColumns = @JoinColumn(name = "phase_id"))
	private List<PhaseAdaptation> focusAdaptations = new ArrayList<>();

	@OneToMany(mappedBy = "phase", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("startDate")
	private List<TrainingWeek> weeks = new ArrayList<>();

	protected TrainingPhase() {
	}

	TrainingPhase(TrainingPlan plan, PhaseType type, String name, int sequence) {
		this.plan = plan;
		this.type = type;
		this.name = name;
		this.sequence = sequence;
	}

	public TrainingWeek addWeek(LocalDate startDate) {
		TrainingWeek week = new TrainingWeek(this, startDate);
		weeks.add(week);
		return week;
	}

	public void removeWeek(TrainingWeek week) {
		weeks.remove(week);
	}

	public void replaceFocusAdaptations(Collection<PhaseAdaptation> adaptations) {
		focusAdaptations.clear();
		focusAdaptations.addAll(adaptations);
	}

	public TrainingPlan getPlan() {
		return plan;
	}

	public PhaseType getType() {
		return type;
	}

	public void setType(PhaseType type) {
		this.type = type;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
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

	public List<PhaseAdaptation> getFocusAdaptations() {
		return focusAdaptations;
	}

	public List<TrainingWeek> getWeeks() {
		return weeks;
	}

}
