package com.climbtraining.notification;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class NotificationResponses {

	private NotificationResponses() {
	}

	/**
	 * {@code payload} depends on {@code type}; people appear as {@code {id, displayName}} under
	 * {@code actor}, dates as ISO strings.
	 */
	public record NotificationResponse(Long id, NotificationType type, Map<String, Object> payload, Instant readAt,
			Instant createdAt) {

		static NotificationResponse from(Notification n) {
			return new NotificationResponse(n.getId(), n.getType(), n.getPayload(), n.getReadAt(), n.getCreatedAt());
		}

	}

	public record NotificationPage(List<NotificationResponse> items, int page, int size, long total, long unread) {

	}

}
