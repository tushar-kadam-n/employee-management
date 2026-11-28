package com.tushar.employee_management.notification;

import org.springframework.context.annotation.Profile;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
@Profile("!dev & !test")
public class SmtpEmailDelivery implements EmailDelivery {
    private final JavaMailSender mailSender;
    private final String from;
    public SmtpEmailDelivery(JavaMailSender mailSender,
            @org.springframework.beans.factory.annotation.Value("${app.mail.from:no-reply@example.invalid}") String from) {
        this.mailSender = mailSender; this.from = from;
    }
    @Override public void send(String recipient, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from); message.setTo(recipient); message.setSubject(subject); message.setText(text);
        mailSender.send(message);
    }
}
