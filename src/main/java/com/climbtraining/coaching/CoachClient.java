package com.climbtraining.coaching;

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
import java.time.Instant;
import java.util.Objects;

/**
 * A coaching relationship. Ending it keeps the row for history; re-linking creates a new row (SPEC §4.1).
 */
@Entity
@Table(name = "coach_client")
public class CoachClient extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "coach_user_id", nullable = false, updatable = false)
	private User coach;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "client_user_id", nullable = false, updatable = false)
	private User client;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private RelationshipStatus status = RelationshipStatus.ACTIVE;

	@Column(name = "started_at", nullable = false, updatable = false)
	private Instant startedAt;

	@Column(name = "ended_at")
	private Instant endedAt;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "ended_by_user_id")
	private User endedBy;

	@Version
	@Column(nullable = false)
	private int version;

	protected CoachClient() {
	}

	public CoachClient(User coach, User client, Instant startedAt) {
		if (Objects.equals(coach.getId(), client.getId())) {
			throw new IllegalArgumentException("A user cannot coach themselves");
		}
		this.coach = coach;
		this.client = client;
		this.startedAt = startedAt;
	}

	public boolean isActive() {
		return status == RelationshipStatus.ACTIVE;
	}

	public boolean involves(User user) {
		return Objects.equals(coach.getId(), user.getId()) || Objects.equals(client.getId(), user.getId());
	}

	public void end(User endedBy, Instant now) {
		this.status = RelationshipStatus.ENDED;
		this.endedBy = endedBy;
		this.endedAt = now;
	}

	public User getCoach() {
		return coach;
	}

	public User getClient() {
		return client;
	}

	public RelationshipStatus getStatus() {
		return status;
	}

	public Instant getStartedAt() {
		return startedAt;
	}

	public Instant getEndedAt() {
		return endedAt;
	}

}
