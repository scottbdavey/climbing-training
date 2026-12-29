package com.climbtraining.plan;

import com.climbtraining.coaching.RelationshipEndedEvent;
import com.climbtraining.user.User;
import com.climbtraining.user.UserRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Removes an ex-coach's upcoming sessions from the client's plans when a relationship ends (SPEC §6.3).
 * Runs synchronously inside the ending transaction, so the relationship never ends without the clean-up.
 * Past and locked sessions stay as history, and plans the coach created stay with the client.
 */
@Component
class OffboardingListener {

	private static final Logger log = LoggerFactory.getLogger(OffboardingListener.class);

	private final UserRepository users;

	private final SessionService sessions;

	private final Clock clock;

	private final ApplicationEventPublisher events;

	OffboardingListener(UserRepository users, SessionService sessions, Clock clock, ApplicationEventPublisher events) {
		this.users = users;
		this.sessions = sessions;
		this.clock = clock;
		this.events = events;
	}

	@EventListener
	void on(RelationshipEndedEvent event) {
		User coach = users.getReferenceById(event.coachId());
		User client = users.findById(event.clientId()).orElseThrow();
		LocalDate clientToday = LocalDate.now(clock.withZone(ZoneId.of(client.getTimezone())));
		int cancelled = sessions.cancelFutureSessionsOf(coach, client, clientToday);
		if (cancelled > 0) {
			events.publishEvent(new SessionEvents.SessionsRemoved(client.getId(), coach.getId(), cancelled));
		}
		log.info("Relationship {} ended: cancelled {} upcoming session(s)", event.relationshipId(), cancelled);
	}

}
