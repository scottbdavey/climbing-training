package com.climbtraining.mail;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Writes emails to the log instead of sending them. Development and tests only: bodies contain tokens. */
@Component
@ConditionalOnProperty(name = "app.mail.provider", havingValue = "logging", matchIfMissing = true)
class LoggingEmailSender implements EmailSender {

	private static final Logger log = LoggerFactory.getLogger(LoggingEmailSender.class);

	@Override
	public void send(EmailMessage message) {
		log.info("Email to={} subject=\"{}\"\n{}", message.to(), message.subject(), message.body());
	}

}
