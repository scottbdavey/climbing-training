package com.climbtraining.injury;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.reference.BodyArea;
import com.climbtraining.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * An injury the athlete records (SPEC §4.10). Health data: never logged. With {@code SELECTED_COACHES}
 * visibility only the coaches in {@code coaches} may see it.
 */
@Entity
@Table(name = "injury")
public class Injury extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, updatable = false)
	private User user;

	@Enumerated(EnumType.STRING)
	@Column(name = "body_area", nullable = false, length = 16)
	private BodyArea bodyArea;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 8)
	private InjurySide side;

	@Column(nullable = false)
	private short severity;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private InjuryStatus status = InjuryStatus.ACTIVE;

	@Column(name = "onset_date", nullable = false)
	private LocalDate onsetDate;

	@Column(name = "resolved_date")
	private LocalDate resolvedDate;

	@Column(length = 4000)
	private String notes;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 24)
	private InjuryVisibility visibility = InjuryVisibility.ALL_COACHES;

	@ManyToMany
	@JoinTable(name = "injury_coach_access", joinColumns = @JoinColumn(name = "injury_id"),
			inverseJoinColumns = @JoinColumn(name = "coach_user_id"))
	private Set<User> coaches = new HashSet<>();

	@Version
	@Column(nullable = false)
	private int version;

	protected Injury() {
	}

	Injury(User user, BodyArea bodyArea, InjurySide side, int severity, LocalDate onsetDate) {
		this.user = user;
		this.bodyArea = bodyArea;
		this.side = side;
		this.severity = (short) severity;
		this.onsetDate = onsetDate;
	}

	/** ALL_COACHES clears any chosen coaches, so re-restricting later starts from nobody. */
	void restrictTo(InjuryVisibility visibility, Collection<User> chosen) {
		this.visibility = visibility;
		coaches.clear();
		if (visibility == InjuryVisibility.SELECTED_COACHES) {
			coaches.addAll(chosen);
		}
	}

	public boolean isActive() {
		return status == InjuryStatus.ACTIVE;
	}

	public User getUser() {
		return user;
	}

	public BodyArea getBodyArea() {
		return bodyArea;
	}

	void setBodyArea(BodyArea bodyArea) {
		this.bodyArea = bodyArea;
	}

	public InjurySide getSide() {
		return side;
	}

	void setSide(InjurySide side) {
		this.side = side;
	}

	public int getSeverity() {
		return severity;
	}

	void setSeverity(int severity) {
		this.severity = (short) severity;
	}

	public InjuryStatus getStatus() {
		return status;
	}

	void setStatus(InjuryStatus status) {
		this.status = status;
	}

	public LocalDate getOnsetDate() {
		return onsetDate;
	}

	void setOnsetDate(LocalDate onsetDate) {
		this.onsetDate = onsetDate;
	}

	public LocalDate getResolvedDate() {
		return resolvedDate;
	}

	void setResolvedDate(LocalDate resolvedDate) {
		this.resolvedDate = resolvedDate;
	}

	public String getNotes() {
		return notes;
	}

	void setNotes(String notes) {
		this.notes = notes;
	}

	public InjuryVisibility getVisibility() {
		return visibility;
	}

	public Set<User> getCoaches() {
		return coaches;
	}

}
