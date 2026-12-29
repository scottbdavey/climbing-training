package com.climbtraining.goal;

import com.climbtraining.reference.ReferenceDataResponses.GradeRef;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

public final class GoalResponses {

	private GoalResponses() {
	}

	public record GoalAdaptationResponse(String code, String name, int priority) {

		static GoalAdaptationResponse from(GoalAdaptation adaptation) {
			return new GoalAdaptationResponse(adaptation.getAdaptation().getCode(),
					adaptation.getAdaptation().getName(), adaptation.getPriority());
		}

	}

	private static final Comparator<GoalAdaptationResponse> BY_PRIORITY = Comparator
		.comparingInt(GoalAdaptationResponse::priority)
		.thenComparing(GoalAdaptationResponse::code);

	public record GoalResponse(Long id, String title, String description, ClimbingDiscipline discipline,
			GradeRef targetGrade, LocalDate targetDate, GoalStatus status, List<GoalAdaptationResponse> adaptations,
			Instant createdAt, Instant updatedAt) {

		public static GoalResponse from(Goal goal) {
			return new GoalResponse(goal.getId(), goal.getTitle(), goal.getDescription(), goal.getDiscipline(),
					GradeRef.from(goal.getTargetGrade()), goal.getTargetDate(), goal.getStatus(),
					goal.getAdaptations()
						.stream()
						.map(GoalAdaptationResponse::from)
						.sorted(BY_PRIORITY)
						.toList(),
					goal.getCreatedAt(),
					goal.getUpdatedAt());
		}

	}

	public record EventResponse(Long id, String name, TrainingEventType type, String location, LocalDate startDate,
			LocalDate endDate, Instant createdAt, Instant updatedAt) {

		public static EventResponse from(TrainingEvent event) {
			return new EventResponse(event.getId(), event.getName(), event.getType(), event.getLocation(),
					event.getStartDate(), event.getEndDate(), event.getCreatedAt(), event.getUpdatedAt());
		}

	}

}
