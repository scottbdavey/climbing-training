package com.climbtraining.plan;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.goal.Goal;
import com.climbtraining.goal.TrainingEvent;
import com.climbtraining.user.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * A periodized plan. It always belongs to the athlete ({@code owner}), even when a coach built it
 * (SPEC §4.3). The version is bumped on every structural change so concurrent structure edits conflict.
 */
@Entity
@Table(name = "training_plan")
public class TrainingPlan extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "owner_user_id", nullable = false, updatable = false)
	private User owner;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "created_by_user_id", updatable = false)
	private User createdBy;

	@Column(nullable = false, length = 200)
	private String name;

	@Column(length = 4000)
	private String description;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "goal_id")
	private Goal goal;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "event_id")
	private TrainingEvent event;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private PlanStatus status = PlanStatus.DRAFT;

	@OneToMany(mappedBy = "plan", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("sequence")
	private List<TrainingPhase> phases = new ArrayList<>();

	@Version
	@Column(nullable = false)
	private int version;

	protected TrainingPlan() {
	}

	public TrainingPlan(User owner, User createdBy, String name) {
		this.owner = owner;
		this.createdBy = createdBy;
		this.name = name;
	}

	public boolean isCreatedBy(User user) {
		return createdBy != null && Objects.equals(createdBy.getId(), user.getId());
	}

	public boolean isOwnedBy(User user) {
		return Objects.equals(owner.getId(), user.getId());
	}

	public TrainingPhase addPhase(PhaseType type, String name) {
		int next = phases.stream().mapToInt(TrainingPhase::getSequence).max().orElse(0) + 1;
		TrainingPhase phase = new TrainingPhase(this, type, name, next);
		phases.add(phase);
		return phase;
	}

	/** Moves {@code phase} to 1-based {@code position} and renumbers the rest contiguously. */
	public void movePhase(TrainingPhase phase, int position) {
		List<TrainingPhase> ordered = new ArrayList<>(phases);
		ordered.sort(Comparator.comparingInt(TrainingPhase::getSequence));
		ordered.remove(phase);
		ordered.add(Math.min(Math.max(position, 1), ordered.size() + 1) - 1, phase);
		for (int i = 0; i < ordered.size(); i++) {
			ordered.get(i).setSequence(i + 1);
		}
	}

	public void removePhase(TrainingPhase phase) {
		phases.remove(phase);
		int sequence = 1;
		for (TrainingPhase remaining : phases.stream()
			.sorted(Comparator.comparingInt(TrainingPhase::getSequence))
			.toList()) {
			remaining.setSequence(sequence++);
		}
	}

	public List<TrainingWeek> weeks() {
		return phases.stream().flatMap(phase -> phase.getWeeks().stream()).toList();
	}

	public User getOwner() {
		return owner;
	}

	public User getCreatedBy() {
		return createdBy;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getDescription() {
		return description;
	}

	public void setDescription(String description) {
		this.description = description;
	}

	public Goal getGoal() {
		return goal;
	}

	public void setGoal(Goal goal) {
		this.goal = goal;
	}

	public TrainingEvent getEvent() {
		return event;
	}

	public void setEvent(TrainingEvent event) {
		this.event = event;
	}

	public PlanStatus getStatus() {
		return status;
	}

	public void setStatus(PlanStatus status) {
		this.status = status;
	}

	public List<TrainingPhase> getPhases() {
		return phases;
	}

	public int getVersion() {
		return version;
	}

}
