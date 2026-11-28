package com.tushar.employee_management.notification;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
@Component @Profile({"dev", "test"})
public class DevelopmentSmsDelivery implements SmsDelivery {
    private static final Logger log = LoggerFactory.getLogger(DevelopmentSmsDelivery.class);
    @Override public void send(String phoneNumber, String message) { log.info("[DEV SMS] to={} message={}", phoneNumber, message); }
}
