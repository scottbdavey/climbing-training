package com.climbtraining.goal;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDate;

/** A trip, competition or season a plan can build towards. Dates are local to the athlete (SPEC §7.1). */
@Entity
@Table(name = "training_event")
public class TrainingEvent extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, updatable = false)
	private User user;

	@Column(nullable = false, length = 200)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 24)
	private TrainingEventType type;

	@Column(length = 200)
	private String location;

	@Column(name = "start_date", nullable = false)
	private LocalDate startDate;

	@Column(name = "end_date", nullable = false)
	private LocalDate endDate;

	@Version
	@Column(nullable = false)
	private int version;

	protected TrainingEvent() {
	}

	public TrainingEvent(User user, String name, TrainingEventType type, LocalDate startDate, LocalDate endDate) {
		this.user = user;
		this.name = name;
		this.type = type;
		this.startDate = startDate;
		this.endDate = endDate;
	}

	public User getUser() {
		return user;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public TrainingEventType getType() {
		return type;
	}

	public void setType(TrainingEventType type) {
		this.type = type;
	}

	public String getLocation() {
		return location;
	}

	public void setLocation(String location) {
		this.location = location;
	}

	public LocalDate getStartDate() {
		return startDate;
	}

	public LocalDate getEndDate() {
		return endDate;
	}

	public void setDates(LocalDate startDate, LocalDate endDate) {
		this.startDate = startDate;
		this.endDate = endDate;
	}

	public int getVersion() {
		return version;
	}

}
