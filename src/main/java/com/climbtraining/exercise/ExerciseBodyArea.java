package com.climbtraining.exercise;

import com.climbtraining.reference.BodyArea;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** How heavily an exercise loads a body area; used to filter exercises around injuries (SPEC §5). */
@Embeddable
public class ExerciseBodyArea {

	@Enumerated(EnumType.STRING)
	@Column(name = "body_area", nullable = false, length = 16)
	private BodyArea bodyArea;

	@Enumerated(EnumType.STRING)
	@Column(name = "load_level", nullable = false, length = 16)
	private LoadLevel loadLevel;

	protected ExerciseBodyArea() {
	}

	public ExerciseBodyArea(BodyArea bodyArea, LoadLevel loadLevel) {
		this.bodyArea = bodyArea;
		this.loadLevel = loadLevel;
	}

	public BodyArea getBodyArea() {
		return bodyArea;
	}

	public LoadLevel getLoadLevel() {
		return loadLevel;
	}

}
