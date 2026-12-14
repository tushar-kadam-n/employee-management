package com.tushar.employee_management.auth;

public record SetupEmailResult(Status status, String message) {
    public enum Status { SENT, DELIVERY_FAILED, THROTTLED, ALREADY_ACTIVATED }
}
