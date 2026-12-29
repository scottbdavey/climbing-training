package com.climbtraining.auth;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param jwtSecret base64-encoded HMAC key (at least 32 bytes). If blank, a random key is generated at
 * startup, so tokens do not survive a restart — fine for local development, never for production.
 */
@ConfigurationProperties("app.auth")
public record AuthProperties(String jwtSecret, @DefaultValue("climb-training") String issuer,
		@DefaultValue("15m") Duration accessTokenTtl, @DefaultValue("30d") Duration refreshTokenTtl,
		@DefaultValue("24h") Duration emailVerificationTtl, @DefaultValue("1h") Duration passwordResetTtl,
		@DefaultValue("5") int maxFailedLogins, @DefaultValue("15m") Duration lockDuration) {

}
