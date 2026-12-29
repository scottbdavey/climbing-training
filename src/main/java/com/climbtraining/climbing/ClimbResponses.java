package com.climbtraining.climbing;

import com.climbtraining.gym.GymResponses.GymSummary;
import com.climbtraining.reference.Grade;
import com.climbtraining.reference.GradeConverter;
import java.math.BigDecimal;
import java.time.Instant;

public final class ClimbResponses {

	private ClimbResponses() {
	}

	/**
	 * A grade as entered, with {@code display}: the closest grade in the viewer's preferred system for this
	 * scale, when that differs (SPEC §9, e.g. Font entered, V preferred).
	 */
	public record ClimbGrade(Long id, String system, String label, BigDecimal normalizedDifficulty, String display) {

		public static ClimbGrade from(Grade grade, GradeConverter.ForViewer converter) {
			return grade == null ? null
					: new ClimbGrade(grade.getId(), grade.getSystem().getCode(), grade.getLabel(),
							grade.getNormalizedDifficulty(), converter.display(grade).map(Grade::getLabel).orElse(null));
		}

	}

	public record ClimbResponse(Long id, String name, ClimbDiscipline discipline, ClimbGrade grade, GymSummary gym,
			String cragText, BoardType boardType, Integer boardAngleDeg, boolean project, Instant sentAt) {

		public static ClimbResponse from(Climb climb, GradeConverter.ForViewer converter) {
			return new ClimbResponse(climb.getId(), climb.getName(), climb.getDiscipline(),
					ClimbGrade.from(climb.getGrade(), converter), GymSummary.from(climb.getGym()), climb.getCragText(),
					climb.getBoardType(),
					climb.getBoardAngleDeg(), climb.isProject(), climb.getSentAt());
		}

	}

}
