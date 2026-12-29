package com.climbtraining.mail;

/**
 * Published inside a transaction; the email is sent only after commit. {@code token} is the raw
 * one-time token and is never persisted.
 */
public record AuthEmailEvent(Kind kind, String to, String displayName, String token) {

	public enum Kind {

		EMAIL_VERIFICATION, PASSWORD_RESET

	}

}
