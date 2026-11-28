package com.tushar.employee_management.notification;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
@Component @Profile("!dev & !test")
public class WebhookSmsDelivery implements SmsDelivery {
    private final String url; private final String token;
    public WebhookSmsDelivery(@Value("${app.sms.webhook-url:}") String url, @Value("${app.sms.webhook-token:}") String token) { this.url=url; this.token=token; }
    @Override public void send(String phoneNumber, String message) {
        if (url.isBlank()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "SMS delivery is not configured.");
        RestClient client = RestClient.builder().baseUrl(url).build();
        var request = client.post().contentType(MediaType.APPLICATION_JSON).body(Map.of("to", phoneNumber, "message", message));
        if (!token.isBlank()) request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        request.retrieve().toBodilessEntity();
    }
}
