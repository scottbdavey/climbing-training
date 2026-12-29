package com.climbtraining.notification;

import com.climbtraining.common.error.ApiException;
import com.climbtraining.notification.NotificationResponses.NotificationPage;
import com.climbtraining.notification.NotificationResponses.NotificationResponse;
import com.climbtraining.user.User;
import java.time.Clock;
import java.util.Map;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The signed-in user's own feed; nobody else's notifications are ever reachable (SPEC §6.1). */
@Service
public class NotificationService {

	private final NotificationRepository notifications;

	private final Clock clock;

	public NotificationService(NotificationRepository notifications, Clock clock) {
		this.notifications = notifications;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public NotificationPage list(Long userId, boolean unreadOnly, Pageable pageable) {
		Page<Notification> page = unreadOnly
				? notifications.findByRecipientIdAndReadAtIsNullOrderByCreatedAtDescIdDesc(userId, pageable)
				: notifications.findByRecipientIdOrderByCreatedAtDescIdDesc(userId, pageable);
		return new NotificationPage(page.map(NotificationResponse::from).getContent(), page.getNumber(),
				page.getSize(), page.getTotalElements(), notifications.countByRecipientIdAndReadAtIsNull(userId));
	}

	@Transactional
	public NotificationResponse markRead(Long userId, Long notificationId) {
		Notification notification = notifications.findByIdAndRecipientId(notificationId, userId)
			.orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "notification-not-found",
					"Notification not found."));
		notification.markRead(clock.instant());
		return NotificationResponse.from(notification);
	}

	@Transactional
	public void markAllRead(Long userId) {
		notifications.markAllRead(userId, clock.instant());
	}

	/** Called by {@link NotificationListener} in its own transaction, after the triggering change commits. */
	@Transactional
	void create(User recipient, NotificationType type, Map<String, Object> payload) {
		notifications.save(new Notification(recipient, type, payload));
	}

}
