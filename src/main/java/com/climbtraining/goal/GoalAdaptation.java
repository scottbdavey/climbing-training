package com.climbtraining.goal;

import com.climbtraining.reference.Adaptation;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/** A target adaptation for a goal; priority 1 is most important (SPEC §4.2). */
@Embeddable
public class GoalAdaptation {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "adaptation_id", nullable = false)
	private Adaptation adaptation;

	@Column(nullable = false)
	private short priority;

	protected GoalAdaptation() {
	}

	public GoalAdaptation(Adaptation adaptation, int priority) {
		this.adaptation = adaptation;
		this.priority = (short) priority;
	}

	public Adaptation getAdaptation() {
		return adaptation;
	}

	public int getPriority() {
		return priority;
	}

}
