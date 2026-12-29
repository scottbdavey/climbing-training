package com.climbtraining.mail;

import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Sends auth and invite emails after the business transaction commits. Failures are retried and logged but never
 * affect the original request (SPEC §7.5).
 */
@Component
@EnableConfigurationProperties(MailProperties.class)
class EmailEventListener {

	private static final Logger log = LoggerFactory.getLogger(EmailEventListener.class);

	private final EmailSender emailSender;

	private final MailProperties properties;

	EmailEventListener(EmailSender emailSender, MailProperties properties) {
		this.emailSender = emailSender;
		this.properties = properties;
	}

	@Async
	@TransactionalEventListener
	void on(AuthEmailEvent event) {
		sendWithRetry(render(event), event.kind().name());
	}

	@Async
	@TransactionalEventListener
	void on(InviteEmailEvent event) {
		sendWithRetry(render(event), "INVITE");
	}

	private void sendWithRetry(EmailMessage message, String kind) {
		for (int attempt = 1; attempt <= properties.maxAttempts(); attempt++) {
			try {
				emailSender.send(message);
				return;
			}
			catch (RuntimeException ex) {
				log.warn("Sending {} email failed (attempt {}/{})", kind, attempt, properties.maxAttempts(), ex);
				sleepBeforeRetry(attempt);
			}
		}
		log.error("Giving up sending {} email after {} attempts", kind, properties.maxAttempts());
	}

	private EmailMessage render(AuthEmailEvent event) {
		return switch (event.kind()) {
			case EMAIL_VERIFICATION -> new EmailMessage(event.to(), "Verify your email",
					"""
					Hi %s,

					Confirm your email address for Climb Training:
					%s

					This link expires in 24 hours.
					""".formatted(event.displayName(), link("/verify-email", event.token())));
			case PASSWORD_RESET -> new EmailMessage(event.to(), "Reset your password",
					"""
					Hi %s,

					Someone asked to reset your Climb Training password. If this was you, use:
					%s

					This link expires in 1 hour. If you didn't ask for this, you can ignore this email.
					""".formatted(event.displayName(), link("/reset-password", event.token())));
		};
	}

	private EmailMessage render(InviteEmailEvent event) {
		String request = event.inviterIsCoach() ? "%s has invited you to be their client on Climb Training."
				: "%s has asked you to be their coach on Climb Training.";
		String intro = request.formatted(event.inviterName());
		if (event.code() == null) {
			return new EmailMessage(event.to(), "New coaching invite from " + event.inviterName(), """
					Hi %s,

					%s
					Open your invites to accept or decline:
					%s

					This invite expires in 14 days.
					""".formatted(event.recipientName(), intro, link("/invites", null)));
		}
		return new EmailMessage(event.to(), event.inviterName() + " invited you to Climb Training", """
				Hi,

				%s
				Create an account with this email address, then accept the invite from your invites list, \
				or redeem it with this code:

				%s

				Accept here: %s

				This invite expires in 14 days.
				""".formatted(intro, event.code(), link("/invites/redeem", event.code())));
	}

	private String link(String path, String token) {
		return UriComponentsBuilder.fromUriString(properties.linkBaseUrl())
			.path(path)
			.queryParamIfPresent("token", Optional.ofNullable(token))
			.toUriString();
	}

	private static void sleepBeforeRetry(int attempt) {
		try {
			Thread.sleep(500L * attempt);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}

}
