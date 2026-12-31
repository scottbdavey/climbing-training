package com.climbtraining.mail;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param linkBaseUrl base URL used to build links in emails (e.g. the future client app)
 */
@ConfigurationProperties("app.mail")
public record MailProperties(@DefaultValue("logging") String provider,
                             @DefaultValue("no-reply@climbtraining.local") String from,
                             @DefaultValue("http://localhost:8080") String linkBaseUrl,
                             @DefaultValue("3") int maxAttempts,
							 @DefaultValue("") String resendApiKey) {

}
