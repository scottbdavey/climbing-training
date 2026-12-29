package com.climbtraining.plan;

import com.climbtraining.reference.Adaptation;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/** A phase's focus adaptation; priority 1 is most important (same pattern as goal adaptations). */
@Embeddable
public class PhaseAdaptation {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "adaptation_id", nullable = false)
	private Adaptation adaptation;

	@Column(nullable = false)
	private short priority;

	protected PhaseAdaptation() {
	}

	public PhaseAdaptation(Adaptation adaptation, int priority) {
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
