package com.climbtraining.goal;

import com.climbtraining.reference.GradeScale;

public enum ClimbingDiscipline {

	BOULDER, SPORT, TRAD, ALPINE, OTHER;

	/** The grade scale a target grade must be on, or null when any scale is acceptable. */
	public GradeScale gradeScale() {
		return switch (this) {
			case BOULDER -> GradeScale.BOULDER;
			case SPORT, TRAD, ALPINE -> GradeScale.ROUTE;
			case OTHER -> null;
		};
	}

}
