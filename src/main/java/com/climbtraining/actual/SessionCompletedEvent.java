package com.climbtraining.actual;

/** The athlete linked an actual session to a session someone else authored (SPEC §4.11). */
public record SessionCompletedEvent(Long scheduledSessionId, Long actualSessionId, Long athleteId, Long authorId) {

}
