package com.climbtraining.mail;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@ConditionalOnProperty(
        name = "app.mail.provider",
        havingValue = "resend"
)
class ResendEmailSender implements EmailSender {

    private final RestClient restClient;
    private final MailProperties properties;

    ResendEmailSender(
            RestClient.Builder builder,
            MailProperties properties
    ) {
        this.properties = properties;
        this.restClient = builder
                .baseUrl("https://api.resend.com")
                .defaultHeader(
                        "Authorization",
                        "Bearer " + properties.resendApiKey()
                )
                .build();
    }

    @Override
    public void send(EmailMessage message) {
        restClient.post()
                .uri("/emails")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "from", properties.from(),
                        "to", message.to(),
                        "subject", message.subject(),
                        "text", message.body()
                ))
                .retrieve()
                .toBodilessEntity();
    }
}
