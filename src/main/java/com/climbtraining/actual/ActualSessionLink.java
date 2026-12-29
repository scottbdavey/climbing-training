package com.climbtraining.actual;

import com.climbtraining.common.persistence.BaseEntity;
import com.climbtraining.plan.ScheduledSession;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

/** "This actual session satisfied that scheduled session." A scheduled session has at most one. */
@Entity
@Table(name = "actual_session_link")
public class ActualSessionLink extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "actual_session_id", nullable = false, updatable = false)
	private ActualSession actualSession;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "scheduled_session_id", nullable = false, updatable = false)
	private ScheduledSession scheduledSession;

	@Column(name = "linked_at", nullable = false, updatable = false)
	private Instant linkedAt;

	protected ActualSessionLink() {
	}

	ActualSessionLink(ActualSession actualSession, ScheduledSession scheduledSession, Instant linkedAt) {
		this.actualSession = actualSession;
		this.scheduledSession = scheduledSession;
		this.linkedAt = linkedAt;
	}

	public ActualSession getActualSession() {
		return actualSession;
	}

	public ScheduledSession getScheduledSession() {
		return scheduledSession;
	}

	public Instant getLinkedAt() {
		return linkedAt;
	}

}
