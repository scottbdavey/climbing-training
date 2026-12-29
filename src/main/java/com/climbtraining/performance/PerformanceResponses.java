package com.climbtraining.performance;

import com.climbtraining.plan.GripType;
import com.climbtraining.plan.LoadType;
import com.climbtraining.plan.PlanResponses.ExerciseRef;
import com.climbtraining.plan.PlanResponses.UserRef;
import java.math.BigDecimal;
import java.time.LocalDate;

public final class PerformanceResponses {

	private PerformanceResponses() {
	}

	public record TestResponse(Long id, ExerciseRef exercise, LocalDate testedOn, UserRef recordedBy, Integer edgeMm,
			GripType gripType, Integer durationSeconds, Integer reps, LoadType loadType, BigDecimal loadValue,
			BigDecimal bodyWeightKgAtTest, String notes, Long actualSessionId) {

		static TestResponse from(PerformanceTest t) {
			return new TestResponse(t.getId(),
					new ExerciseRef(t.getExercise().getId(), t.getExercise().getSlug(), t.getExercise().getName()),
					t.getTestedOn(),
					t.getRecordedBy() == null ? null
							: new UserRef(t.getRecordedBy().getId(), t.getRecordedBy().getDisplayName()),
					t.getEdgeMm(), t.getGripType(), t.getDurationSeconds(), t.getReps(), t.getLoadType(),
					t.getLoadValue(), t.getBodyWeightKgAtTest(), t.getNotes(), t.getActualSessionId());
		}

	}

}
