package com.climbtraining.climbing;

import com.climbtraining.reference.GradeScale;

public enum ClimbDiscipline {

	BOULDER, SPORT, TRAD, TOP_ROPE, BOARD;

	/** Boulders and board problems use the boulder scale; everything roped uses the route scale. */
	public GradeScale gradeScale() {
		return this == BOULDER || this == BOARD ? GradeScale.BOULDER : GradeScale.ROUTE;
	}

}
