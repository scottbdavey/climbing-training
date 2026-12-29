package com.climbtraining.exercise;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

/** A related exercise and how it relates to this one (the variation is EASIER/HARDER/an ALTERNATIVE). */
@Embeddable
public class ExerciseVariation {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "variation_exercise_id", nullable = false)
	private Exercise variation;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private VariationRelation relation;

	protected ExerciseVariation() {
	}

	public ExerciseVariation(Exercise variation, VariationRelation relation) {
		this.variation = variation;
		this.relation = relation;
	}

	public Exercise getVariation() {
		return variation;
	}

	public VariationRelation getRelation() {
		return relation;
	}

}
