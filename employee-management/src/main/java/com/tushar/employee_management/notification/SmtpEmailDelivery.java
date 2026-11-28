package com.tushar.employee_management.notification;

import org.springframework.context.annotation.Profile;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;

@Component
@Profile("!dev & !test")
public class SmtpEmailDelivery implements EmailDelivery {
    private final JavaMailSender mailSender;
    private final String from;
    private final String fromName;
    private final String host;
    private final boolean smtpAuth;
    private final String username;
    private final String password;
    public SmtpEmailDelivery(JavaMailSender mailSender,
            @org.springframework.beans.factory.annotation.Value("${app.mail.from:}") String from,
            @org.springframework.beans.factory.annotation.Value("${app.mail.from-name:Employee Management}") String fromName,
            @org.springframework.beans.factory.annotation.Value("${spring.mail.host:}") String host,
            @org.springframework.beans.factory.annotation.Value("${spring.mail.properties.mail.smtp.auth:false}") boolean smtpAuth,
            @org.springframework.beans.factory.annotation.Value("${spring.mail.username:}") String username,
            @org.springframework.beans.factory.annotation.Value("${spring.mail.password:}") String password) {
        this.mailSender = mailSender; this.from = from; this.fromName = fromName; this.host = host;
        this.smtpAuth = smtpAuth; this.username = username; this.password = password;
        if (host.isBlank() || from.isBlank()) throw new IllegalStateException("Configure EMS_SMTP_HOST and EMS_MAIL_FROM for production email delivery.");
        if (smtpAuth && (username.isBlank() || password.isBlank())) throw new IllegalStateException("Configure EMS_SMTP_USERNAME and EMS_SMTP_PASSWORD when EMS_SMTP_AUTH is enabled.");
    }
    @Override public void send(String recipient, String subject, String text) {
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            helper.setFrom(from, fromName); helper.setTo(recipient); helper.setSubject(subject); helper.setText(text, false);
            mailSender.send(message);
        } catch (MessagingException | java.io.UnsupportedEncodingException exception) {
            throw new IllegalStateException("Unable to compose account email.", exception);
        }
    }
}
