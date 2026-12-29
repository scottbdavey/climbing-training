package com.climbtraining.actual;

import com.climbtraining.climbing.Climb;
import com.climbtraining.common.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;

/** One go on a climb. {@code attemptNumber} counts within the climbing session. */
@Entity
@Table(name = "climbing_attempt")
public class ClimbingAttempt extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "climbing_session_id", nullable = false, updatable = false)
	private ClimbingSession climbingSession;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "climb_id", nullable = false, updatable = false)
	private Climb climb;

	@Column(name = "attempt_number", nullable = false)
	private int attemptNumber;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private AttemptStyle style;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private AttemptResult result;

	@Column(name = "highpoint_pct")
	private Short highpointPct;

	@Column(name = "rest_before_s")
	private Integer restBeforeSeconds;

	@Column(precision = 3, scale = 1)
	private BigDecimal rpe;

	@Column(length = 2000)
	private String notes;

	protected ClimbingAttempt() {
	}

	ClimbingAttempt(ClimbingSession climbingSession, Climb climb, int attemptNumber, AttemptStyle style,
			AttemptResult result) {
		this.climbingSession = climbingSession;
		this.climb = climb;
		this.attemptNumber = attemptNumber;
		this.style = style;
		this.result = result;
	}

	public boolean isSend() {
		return result == AttemptResult.SEND;
	}

	public ClimbingSession getClimbingSession() {
		return climbingSession;
	}

	public Climb getClimb() {
		return climb;
	}

	public int getAttemptNumber() {
		return attemptNumber;
	}

	void setAttemptNumber(int attemptNumber) {
		this.attemptNumber = attemptNumber;
	}

	public AttemptStyle getStyle() {
		return style;
	}

	void setStyle(AttemptStyle style) {
		this.style = style;
	}

	public AttemptResult getResult() {
		return result;
	}

	void setResult(AttemptResult result) {
		this.result = result;
	}

	public Integer getHighpointPct() {
		return highpointPct == null ? null : highpointPct.intValue();
	}

	void setHighpointPct(Integer highpointPct) {
		this.highpointPct = highpointPct == null ? null : highpointPct.shortValue();
	}

	public Integer getRestBeforeSeconds() {
		return restBeforeSeconds;
	}

	void setRestBeforeSeconds(Integer restBeforeSeconds) {
		this.restBeforeSeconds = restBeforeSeconds;
	}

	public BigDecimal getRpe() {
		return rpe;
	}

	void setRpe(BigDecimal rpe) {
		this.rpe = rpe;
	}

	public String getNotes() {
		return notes;
	}

	void setNotes(String notes) {
		this.notes = notes;
	}

}
