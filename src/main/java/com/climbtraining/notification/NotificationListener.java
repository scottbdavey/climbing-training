package com.climbtraining.notification;

import com.climbtraining.actual.SessionCompletedEvent;
import com.climbtraining.coaching.InviteEvent;
import com.climbtraining.coaching.RelationshipEndedEvent;
import com.climbtraining.plan.PlannedSession;
import com.climbtraining.plan.PlannedSessionRepository;
import com.climbtraining.plan.ScheduledSession;
import com.climbtraining.plan.ScheduledSessionRepository;
import com.climbtraining.plan.SessionEvents;
import com.climbtraining.user.User;
import com.climbtraining.user.UserRepository;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Turns domain events into notifications once the change that caused them has committed (SPEC §4.11), so a
 * rolled-back action never notifies anyone. Each runs in its own transaction; a failure is logged rather
 * than failing a request whose change has already been saved. Payloads snapshot names, titles and dates.
 */
@Component
class NotificationListener {

	private static final Logger log = LoggerFactory.getLogger(NotificationListener.class);

	private final NotificationService notifications;

	private final UserRepository users;

	private final PlannedSessionRepository plannedSessions;

	private final ScheduledSessionRepository scheduledSessions;

	NotificationListener(NotificationService notifications, UserRepository users,
			PlannedSessionRepository plannedSessions, ScheduledSessionRepository scheduledSessions) {
		this.notifications = notifications;
		this.users = users;
		this.plannedSessions = plannedSessions;
		this.scheduledSessions = scheduledSessions;
	}

	@TransactionalEventListener
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	void on(InviteEvent event) {
		NotificationType type = switch (event.type()) {
			case RECEIVED -> NotificationType.INVITE_RECEIVED;
			case ACCEPTED -> NotificationType.INVITE_ACCEPTED;
			case DECLINED -> NotificationType.INVITE_DECLINED;
		};
		notify(event.recipientId(), type, event.actorId(),
				payload("inviteId", event.inviteId(), "direction", event.direction().name()));
	}

	/** The party who didn't end it is told. */
	@TransactionalEventListener
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	void on(RelationshipEndedEvent event) {
		boolean coachEnded = Objects.equals(event.endedById(), event.coachId());
		notify(coachEnded ? event.clientId() : event.coachId(), NotificationType.RELATIONSHIP_ENDED, event.endedById(),
				payload("relationshipId", event.relationshipId(), "endedByRole", coachEnded ? "COACH" : "CLIENT"));
	}

	@TransactionalEventListener
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	void on(SessionEvents.SessionAdded event) {
		plannedSessions.findById(event.plannedSessionId())
			.ifPresent(session -> notify(event.athleteId(), NotificationType.SESSION_ADDED, event.authorId(),
					session(session)));
	}

	@TransactionalEventListener
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	void on(SessionEvents.SessionMoved event) {
		plannedSessions.findById(event.plannedSessionId()).ifPresent(session -> {
			Map<String, Object> payload = session(session);
			payload.put("from", event.from().toString());
			payload.put("to", event.to().toString());
			notify(event.authorId(), NotificationType.SESSION_MOVED, event.athleteId(), payload);
		});
	}

	@TransactionalEventListener
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	void on(SessionEvents.SessionsRemoved event) {
		notify(event.athleteId(), NotificationType.SESSIONS_REMOVED, event.coachId(), payload("count", event.count()));
	}

	@TransactionalEventListener
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	void on(SessionCompletedEvent event) {
		scheduledSessions.findById(event.scheduledSessionId()).ifPresent(scheduled -> {
			Map<String, Object> payload = session(scheduled.getPlannedSession());
			payload.put("scheduledSessionId", scheduled.getId());
			payload.put("actualSessionId", event.actualSessionId());
			payload.put("status", scheduled.getStatus().name());
			notify(event.authorId(), NotificationType.SESSION_COMPLETED, event.athleteId(), payload);
		});
	}

	private void notify(Long recipientId, NotificationType type, Long actorId, Map<String, Object> payload) {
		try {
			User recipient = users.findById(recipientId).filter(User::isActive).orElse(null);
			if (recipient == null) {
				return;
			}
			users.findById(actorId).ifPresent(actor -> payload.put("actor", actor(actor)));
			notifications.create(recipient, type, payload);
		}
		catch (RuntimeException ex) {
			log.warn("Could not create {} notification for user {}", type, recipientId, ex);
		}
	}

	private static Map<String, Object> session(PlannedSession session) {
		ScheduledSession scheduled = session.getScheduled();
		return payload("sessionId", session.getId(), "title", session.getTitle(), "sessionType",
				session.getSessionType().name(), "date", scheduled.getScheduledDate().toString());
	}

	private static Map<String, Object> actor(User user) {
		return payload("id", user.getId(), "displayName", user.getDisplayName());
	}

	private static Map<String, Object> payload(Object... keysAndValues) {
		Map<String, Object> payload = new LinkedHashMap<>();
		for (int i = 0; i < keysAndValues.length; i += 2) {
			payload.put((String) keysAndValues[i], keysAndValues[i + 1]);
		}
		return payload;
	}

}
