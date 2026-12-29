package com.climbtraining.coaching;

/**
 * Published inside the transaction that ends a coaching relationship, so listeners (offboarding, later
 * notifications) run atomically with it (SPEC §6.3).
 */
public record RelationshipEndedEvent(Long relationshipId, Long coachId, Long clientId, Long endedById) {

}
