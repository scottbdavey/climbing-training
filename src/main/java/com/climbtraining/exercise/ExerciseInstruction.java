package com.climbtraining.exercise;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class ExerciseInstruction {

	@Column(name = "step_number", nullable = false)
	private short stepNumber;

	@Column(nullable = false, length = 1000)
	private String text;

	@Column(length = 300)
	private String cue;

	@Column(name = "safety_note", length = 500)
	private String safetyNote;

	protected ExerciseInstruction() {
	}

	public ExerciseInstruction(int stepNumber, String text, String cue, String safetyNote) {
		this.stepNumber = (short) stepNumber;
		this.text = text;
		this.cue = cue;
		this.safetyNote = safetyNote;
	}

	public int getStepNumber() {
		return stepNumber;
	}

	public String getText() {
		return text;
	}

	public String getCue() {
		return cue;
	}

	public String getSafetyNote() {
		return safetyNote;
	}

}
