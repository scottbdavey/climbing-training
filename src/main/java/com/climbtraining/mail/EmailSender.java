package com.climbtraining.mail;

/**
 * Outbound email port (SPEC §7.5). Implementations are selected by {@code app.mail.provider}:
 * {@code logging} (default) or {@code smtp} (e.g. Mailpit in development). A production provider is
 * added later as another implementation.
 */
public interface EmailSender {

	void send(EmailMessage message);

}
