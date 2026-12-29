package com.climbtraining.plan;

import java.time.LocalDate;

/** Schedule changes other people should hear about (SPEC §4.11). Published inside the changing transaction. */
public final class SessionEvents {

	private SessionEvents() {
	}

	/** A coach added a session to the athlete's schedule. */
	public record SessionAdded(Long plannedSessionId, Long athleteId, Long authorId) {

	}

	/** The athlete moved a session someone else authored. */
	public record SessionMoved(Long plannedSessionId, Long athleteId, Long authorId, LocalDate from, LocalDate to) {

	}

	/** Ending a relationship cancelled {@code count} of the coach's upcoming sessions. */
	public record SessionsRemoved(Long athleteId, Long coachId, int count) {

	}

}
