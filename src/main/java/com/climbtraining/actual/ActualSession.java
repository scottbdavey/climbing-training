package com.climbtraining.actual;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.gym.Gym;
import com.climbtraining.plan.ScheduledSession;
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
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A session the athlete actually did (SPEC §4.5). {@code localDate} is the date it started in
 * {@code timezone}, so a session starting at 23:30 belongs to that day.
 */
@Entity
@Table(name = "actual_session")
public class ActualSession extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "athlete_user_id", nullable = false, updatable = false)
	private User athlete;

	@Column(name = "local_date", nullable = false)
	private LocalDate localDate;

	@Column(name = "started_at", nullable = false)
	private Instant startedAt;

	@Column(name = "ended_at")
	private Instant endedAt;

	@Column(nullable = false, length = 64)
	private String timezone;

	@Enumerated(EnumType.STRING)
	@Column(name = "location_type", nullable = false, length = 8)
	private LocationType locationType;

	@Column(name = "location_text", length = 200)
	private String locationText;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "gym_id")
	private Gym gym;

	@Column(name = "session_rpe")
	private Short sessionRpe;

	@Column
	private Short felt;

	@Column(length = 4000)
	private String notes;

	@OneToMany(mappedBy = "actualSession", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("linkedAt, id")
	private List<ActualSessionLink> links = new ArrayList<>();

	@OneToMany(mappedBy = "actualSession", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("sequence")
	private List<ActualExercise> exercises = new ArrayList<>();

	@OneToOne(mappedBy = "actualSession", cascade = CascadeType.ALL, orphanRemoval = true)
	private ClimbingSession climbing;

	@Version
	@Column(nullable = false)
	private int version;

	protected ActualSession() {
	}

	ActualSession(User athlete, Instant startedAt, Instant endedAt, String timezone, LocationType locationType) {
		this.athlete = athlete;
		this.locationType = locationType;
		setTiming(startedAt, endedAt, timezone);
	}

	/** Start, end and zone change together because the local date derives from them. */
	void setTiming(Instant startedAt, Instant endedAt, String timezone) {
		this.startedAt = startedAt;
		this.endedAt = endedAt;
		this.timezone = timezone;
		this.localDate = LocalDate.ofInstant(startedAt, ZoneId.of(timezone));
	}

	ActualSessionLink link(ScheduledSession scheduled, Instant at) {
		ActualSessionLink link = new ActualSessionLink(this, scheduled, at);
		links.add(link);
		return link;
	}

	Optional<ActualSessionLink> findLink(Long scheduledSessionId) {
		return links.stream()
			.filter(link -> Objects.equals(link.getScheduledSession().getId(), scheduledSessionId))
			.findFirst();
	}

	void unlink(ActualSessionLink link) {
		links.remove(link);
	}

	ActualExercise addExercise(ActualExercise exercise) {
		exercises.add(exercise);
		return exercise;
	}

	void removeExercise(ActualExercise exercise) {
		exercises.remove(exercise);
		int sequence = 1;
		for (ActualExercise remaining : exercises) {
			remaining.setSequence(sequence++);
		}
	}

	public Integer getDurationMinutes() {
		return endedAt == null ? null : (int) Duration.between(startedAt, endedAt).toMinutes();
	}

	public User getAthlete() {
		return athlete;
	}

	public LocalDate getLocalDate() {
		return localDate;
	}

	public Instant getStartedAt() {
		return startedAt;
	}

	public Instant getEndedAt() {
		return endedAt;
	}

	public String getTimezone() {
		return timezone;
	}

	public LocationType getLocationType() {
		return locationType;
	}

	void setLocationType(LocationType locationType) {
		this.locationType = locationType;
	}

	public Gym getGym() {
		return gym;
	}

	void setGym(Gym gym) {
		this.gym = gym;
	}

	public String getLocationText() {
		return locationText;
	}

	void setLocationText(String locationText) {
		this.locationText = locationText;
	}

	public Integer getSessionRpe() {
		return sessionRpe == null ? null : sessionRpe.intValue();
	}

	void setSessionRpe(Integer sessionRpe) {
		this.sessionRpe = sessionRpe == null ? null : sessionRpe.shortValue();
	}

	public Integer getFelt() {
		return felt == null ? null : felt.intValue();
	}

	void setFelt(Integer felt) {
		this.felt = felt == null ? null : felt.shortValue();
	}

	public String getNotes() {
		return notes;
	}

	void setNotes(String notes) {
		this.notes = notes;
	}

	public List<ActualSessionLink> getLinks() {
		return links;
	}

	public List<ActualExercise> getExercises() {
		return exercises;
	}

	/** Creates the climbing part on first use. */
	ClimbingSession climbing() {
		if (climbing == null) {
			climbing = new ClimbingSession(this);
		}
		return climbing;
	}

	public ClimbingSession getClimbing() {
		return climbing;
	}

	public int getVersion() {
		return version;
	}

}
