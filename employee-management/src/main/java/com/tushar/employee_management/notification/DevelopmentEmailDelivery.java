package com.tushar.employee_management.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile({"dev", "test"})
public class DevelopmentEmailDelivery implements EmailDelivery {
    private static final Logger log = LoggerFactory.getLogger(DevelopmentEmailDelivery.class);
    @Override public void send(String recipient, String subject, String text) {
        String sanitized = text.replaceAll("(?i)([?&]token=)[^&\\s]+", "$1[REDACTED]");
        log.info("[DEV EMAIL] recipient={} subject={} body={}", recipient, subject, sanitized);
    }
}
