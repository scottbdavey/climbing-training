package com.climbtraining.coaching;

/**
 * Something happened to an invite that its other party should hear about (SPEC §4.11): {@code recipientId}
 * is told that {@code actorId} sent, accepted or declined invite {@code inviteId}.
 */
public record InviteEvent(Type type, Long inviteId, Long recipientId, Long actorId, InviteDirection direction) {

	public enum Type {

		RECEIVED, ACCEPTED, DECLINED

	}

}
