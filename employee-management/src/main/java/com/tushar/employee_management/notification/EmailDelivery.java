package com.tushar.employee_management.notification;

public interface EmailDelivery {
    void send(String recipient, String subject, String text);
}
