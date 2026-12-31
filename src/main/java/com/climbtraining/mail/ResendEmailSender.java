package com.climbtraining.mail;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.Map;

@Component
@ConditionalOnProperty(
        name = "app.mail.provider",
        havingValue = "resend"
)
class ResendEmailSender implements EmailSender {

    private final RestClient restClient;
    private final MailProperties properties;

    ResendEmailSender(MailProperties properties) {
        this.properties = properties;
        this.restClient = RestClient.builder()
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
