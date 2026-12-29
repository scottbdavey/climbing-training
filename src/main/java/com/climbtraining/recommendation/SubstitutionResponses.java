package com.climbtraining.recommendation;

import com.climbtraining.exercise.VariationRelation;
import com.climbtraining.gym.GymResponses.GymSummary;
import com.climbtraining.plan.PlanResponses.ExerciseRef;
import java.util.List;

public final class SubstitutionResponses {

	private SubstitutionResponses() {
	}

	/**
	 * Ranked alternatives for {@code exercise} for one athlete (SPEC §5). {@code gym} is the gym whose
	 * equipment counted; {@code reason} is {@code no-feasible-candidates} when nothing qualified.
	 */
	public record Substitutions(ExerciseRef exercise, Long athleteId, GymSummary gym, List<String> availableEquipment,
			List<Candidate> candidates, String reason) {

	}

	/** {@code relation} is set when the exercise declares this candidate as a variation. */
	public record Candidate(ExerciseRef exercise, VariationRelation relation, int score, List<String> reasons) {

	}

}
