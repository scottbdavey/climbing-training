package com.climbtraining.exercise;

import com.climbtraining.reference.Adaptation;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

@Embeddable
public class ExerciseAdaptation {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "adaptation_id", nullable = false)
	private Adaptation adaptation;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private AdaptationEmphasis emphasis;

	protected ExerciseAdaptation() {
	}

	public ExerciseAdaptation(Adaptation adaptation, AdaptationEmphasis emphasis) {
		this.adaptation = adaptation;
		this.emphasis = emphasis;
	}

	public Adaptation getAdaptation() {
		return adaptation;
	}

	public AdaptationEmphasis getEmphasis() {
		return emphasis;
	}

}
