package com.climbtraining.plan;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.user.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** A session in a plan week. Cancelled rather than deleted so history survives (SPEC §4.3). */
@Entity
@Table(name = "planned_session")
public class PlannedSession extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "week_id", nullable = false)
	private TrainingWeek week;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "author_user_id", updatable = false)
	private User author;

	@Column(nullable = false, length = 200)
	private String title;

	@Enumerated(EnumType.STRING)
	@Column(name = "session_type", nullable = false, length = 24)
	private SessionType sessionType;

	@Column(name = "planned_day_offset", nullable = false)
	private short plannedDayOffset;

	@Column(name = "estimated_duration_min")
	private Integer estimatedDurationMin;

	@Column
	private Short intensity;

	@Column(name = "coach_notes", length = 4000)
	private String coachNotes;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private SessionStatus status = SessionStatus.ACTIVE;

	@Enumerated(EnumType.STRING)
	@Column(name = "cancel_reason", length = 24)
	private CancelReason cancelReason;

	@OneToOne(mappedBy = "plannedSession", cascade = CascadeType.ALL, orphanRemoval = true, optional = false)
	private ScheduledSession scheduled;

	@OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("sequence")
	private List<ExercisePrescription> prescriptions = new ArrayList<>();

	@Version
	@Column(nullable = false)
	private int version;

	protected PlannedSession() {
	}

	public PlannedSession(TrainingWeek week, User author, String title, SessionType sessionType, int dayOffset) {
		this.week = week;
		this.author = author;
		this.title = title;
		this.sessionType = sessionType;
		this.plannedDayOffset = (short) dayOffset;
	}

	/** Creates the 1:1 scheduled session (date = week start + day offset) in the athlete's timezone. */
	public ScheduledSession schedule(User athlete, LocalTime time) {
		this.scheduled = new ScheduledSession(this, athlete, week.getStartDate().plusDays(plannedDayOffset), time);
		return scheduled;
	}

	/**
	 * Re-plans the session onto {@code date}, re-parenting it when the date is in another week. Only the
	 * author re-plans; the scheduled date itself is moved separately.
	 */
	void replanTo(TrainingWeek target, LocalDate date) {
		if (target != week) {
			week.getSessions().remove(this);
			target.addSession(this);
			this.week = target;
		}
		this.plannedDayOffset = (short) ChronoUnit.DAYS.between(target.getStartDate(), date);
	}

	public boolean isAuthoredBy(User user) {
		return author != null && Objects.equals(author.getId(), user.getId());
	}

	public boolean isActive() {
		return status == SessionStatus.ACTIVE;
	}

	/** Locked once its date is before the athlete's today or an actual session is linked (SPEC §6.2). */
	public boolean isLocked(LocalDate athleteToday) {
		return scheduled.getScheduledDate().isBefore(athleteToday) || scheduled.isLinked();
	}

	public void cancel(CancelReason reason) {
		this.status = SessionStatus.CANCELLED;
		this.cancelReason = reason;
		scheduled.cancel();
	}

	public ExercisePrescription addPrescription(ExercisePrescription prescription) {
		prescriptions.add(prescription);
		return prescription;
	}

	public void removePrescription(ExercisePrescription prescription) {
		prescriptions.remove(prescription);
		int sequence = 1;
		for (ExercisePrescription remaining : prescriptions) {
			remaining.setSequence(sequence++);
		}
	}

	public LocalDate getDate() {
		return scheduled.getScheduledDate();
	}

	public TrainingWeek getWeek() {
		return week;
	}

	public User getAuthor() {
		return author;
	}

	public String getTitle() {
		return title;
	}

	public void setTitle(String title) {
		this.title = title;
	}

	public SessionType getSessionType() {
		return sessionType;
	}

	public void setSessionType(SessionType sessionType) {
		this.sessionType = sessionType;
	}

	public int getPlannedDayOffset() {
		return plannedDayOffset;
	}

	public Integer getEstimatedDurationMin() {
		return estimatedDurationMin;
	}

	public void setEstimatedDurationMin(Integer estimatedDurationMin) {
		this.estimatedDurationMin = estimatedDurationMin;
	}

	public Integer getIntensity() {
		return intensity == null ? null : intensity.intValue();
	}

	public void setIntensity(Integer intensity) {
		this.intensity = intensity == null ? null : intensity.shortValue();
	}

	public String getCoachNotes() {
		return coachNotes;
	}

	public void setCoachNotes(String coachNotes) {
		this.coachNotes = coachNotes;
	}

	public SessionStatus getStatus() {
		return status;
	}

	public CancelReason getCancelReason() {
		return cancelReason;
	}

	public ScheduledSession getScheduled() {
		return scheduled;
	}

	public List<ExercisePrescription> getPrescriptions() {
		return prescriptions;
	}

	public int getVersion() {
		return version;
	}

}
