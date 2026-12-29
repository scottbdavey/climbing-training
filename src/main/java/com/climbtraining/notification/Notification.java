package com.climbtraining.notification;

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
import java.time.Instant;
import java.util.Map;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** One entry in a user's in-app feed (SPEC §4.11). */
@Entity
@Table(name = "notification")
public class Notification extends BaseEntity {

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "recipient_user_id", nullable = false, updatable = false)
	private User recipient;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 24, updatable = false)
	private NotificationType type;

	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, updatable = false, columnDefinition = "jsonb")
	private Map<String, Object> payload;

	@Column(name = "read_at")
	private Instant readAt;

	protected Notification() {
	}

	Notification(User recipient, NotificationType type, Map<String, Object> payload) {
		this.recipient = recipient;
		this.type = type;
		this.payload = payload;
	}

	void markRead(Instant at) {
		if (readAt == null) {
			readAt = at;
		}
	}

	public User getRecipient() {
		return recipient;
	}

	public NotificationType getType() {
		return type;
	}

	public Map<String, Object> getPayload() {
		return payload;
	}

	public Instant getReadAt() {
		return readAt;
	}

}
