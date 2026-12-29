package com.climbtraining.mail;

/**
 * Published when an invite is sent to an email address; the email is sent only after commit.
 * {@code recipientName} is null when the address has no account, in which case {@code code} carries the
 * raw invite code (never persisted) so they can redeem it after registering.
 */
public record InviteEmailEvent(String to, String recipientName, String inviterName, boolean inviterIsCoach,
		String code) {

}
