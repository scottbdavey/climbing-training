package com.climbtraining.plan;

import com.climbtraining.common.persistence.BaseEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/** Seven days from {@code startDate}, as local dates in the athlete's timezone (SPEC §7.1). */
@Entity
@Table(name = "training_week")
public class TrainingWeek extends BaseEntity {

	public static final int DAYS = 7;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "phase_id", nullable = false, updatable = false)
	private TrainingPhase phase;

	@Column(name = "start_date", nullable = false)
	private LocalDate startDate;

	@Column(length = 200)
	private String intent;

	@Column(length = 4000)
	private String notes;

	@OneToMany(mappedBy = "week", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("plannedDayOffset, id")
	private List<PlannedSession> sessions = new ArrayList<>();

	protected TrainingWeek() {
	}

	TrainingWeek(TrainingPhase phase, LocalDate startDate) {
		this.phase = phase;
		this.startDate = startDate;
	}

	public LocalDate getEndDate() {
		return startDate.plusDays(DAYS - 1);
	}

	public boolean contains(LocalDate date) {
		return !date.isBefore(startDate) && !date.isAfter(getEndDate());
	}

	public boolean overlaps(LocalDate otherStart) {
		return Math.abs(ChronoUnit.DAYS.between(startDate, otherStart)) < DAYS;
	}

	public PlannedSession addSession(PlannedSession session) {
		sessions.add(session);
		return session;
	}

	public TrainingPhase getPhase() {
		return phase;
	}

	public LocalDate getStartDate() {
		return startDate;
	}

	public void setStartDate(LocalDate startDate) {
		this.startDate = startDate;
	}

	public String getIntent() {
		return intent;
	}

	public void setIntent(String intent) {
		this.intent = intent;
	}

	public String getNotes() {
		return notes;
	}

	public void setNotes(String notes) {
		this.notes = notes;
	}

	public List<PlannedSession> getSessions() {
		return sessions;
	}

}
