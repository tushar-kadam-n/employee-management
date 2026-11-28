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
    private final String url; private final String token; private final String sender;
    public WebhookSmsDelivery(@Value("${app.sms.webhook-url:}") String url, @Value("${app.sms.webhook-token:}") String token,
            @Value("${app.sms.sender-id:}") String sender) {
        this.url=url; this.token=token; this.sender=sender;
        if (url.isBlank()) throw new IllegalStateException("Configure EMS_SMS_WEBHOOK_URL for production SMS delivery.");
        try {
            if (!"https".equalsIgnoreCase(java.net.URI.create(url).getScheme())) throw new IllegalStateException("EMS_SMS_WEBHOOK_URL must use HTTPS.");
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("EMS_SMS_WEBHOOK_URL must be a valid HTTPS URL.", exception);
        }
    }
    @Override public void send(String phoneNumber, String message) {
        RestClient client = RestClient.builder().baseUrl(url).build();
        var payload = new java.util.HashMap<String, String>();
        payload.put("to", phoneNumber); payload.put("message", message);
        if (!sender.isBlank()) payload.put("sender", sender);
        var request = client.post().contentType(MediaType.APPLICATION_JSON).body(payload);
        if (!token.isBlank()) request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        request.retrieve().toBodilessEntity();
    }
}
