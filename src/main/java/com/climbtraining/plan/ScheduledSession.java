package com.climbtraining.plan;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * When a planned session happens on the athlete's calendar (SPEC §4.4). Dates are local to the athlete's
 * timezone at scheduling time. {@code originalDate} never changes, so moves stay auditable.
 */
@Entity
@Table(name = "scheduled_session")
public class ScheduledSession extends BaseEntity {

	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "planned_session_id", nullable = false, updatable = false)
	private PlannedSession plannedSession;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "athlete_user_id", nullable = false, updatable = false)
	private User athlete;

	@Column(name = "scheduled_date", nullable = false)
	private LocalDate scheduledDate;

	@Column(name = "scheduled_time")
	private LocalTime scheduledTime;

	@Column(nullable = false, length = 64)
	private String timezone;

	@Column(name = "original_date", nullable = false, updatable = false)
	private LocalDate originalDate;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "moved_by_user_id")
	private User movedBy;

	@Column(name = "moved_at")
	private Instant movedAt;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private ScheduledStatus status = ScheduledStatus.SCHEDULED;

	@Version
	@Column(nullable = false)
	private int version;

	protected ScheduledSession() {
	}

	ScheduledSession(PlannedSession plannedSession, User athlete, LocalDate date, LocalTime time) {
		this.plannedSession = plannedSession;
		this.athlete = athlete;
		this.scheduledDate = date;
		this.originalDate = date;
		this.scheduledTime = time;
		this.timezone = athlete.getTimezone();
	}

	void cancel() {
		this.status = ScheduledStatus.CANCELLED;
	}

	void moveTo(LocalDate date, LocalTime time, User by, Instant at) {
		this.scheduledDate = date;
		this.scheduledTime = time;
		this.movedBy = by;
		this.movedAt = at;
	}

	void skip() {
		this.status = ScheduledStatus.SKIPPED;
	}

	/** Linked to an actual session: COMPLETED once every prescribed set is logged, otherwise PARTIAL. */
	public void markLinked(boolean allSetsLogged) {
		this.status = allSetsLogged ? ScheduledStatus.COMPLETED : ScheduledStatus.PARTIAL;
	}

	public void markUnlinked() {
		this.status = ScheduledStatus.SCHEDULED;
	}

	/** Only linked sessions are COMPLETED or PARTIAL (SPEC §4.5). */
	public boolean isLinked() {
		return status == ScheduledStatus.COMPLETED || status == ScheduledStatus.PARTIAL;
	}

	public PlannedSession getPlannedSession() {
		return plannedSession;
	}

	public User getAthlete() {
		return athlete;
	}

	public LocalDate getScheduledDate() {
		return scheduledDate;
	}

	public LocalTime getScheduledTime() {
		return scheduledTime;
	}

	public void setScheduledTime(LocalTime scheduledTime) {
		this.scheduledTime = scheduledTime;
	}

	public String getTimezone() {
		return timezone;
	}

	public LocalDate getOriginalDate() {
		return originalDate;
	}

	public User getMovedBy() {
		return movedBy;
	}

	public Instant getMovedAt() {
		return movedAt;
	}

	public ScheduledStatus getStatus() {
		return status;
	}

	public int getVersion() {
		return version;
	}

}
