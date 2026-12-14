package com.tushar.employee_management.auth;

import org.springframework.http.HttpStatus;

public class AccountProvisioningException extends RuntimeException {
    private final String field;
    private final HttpStatus status;

    public AccountProvisioningException(String field, HttpStatus status, String message) {
        super(message);
        this.field = field;
        this.status = status;
    }

    public String getField() { return field; }
    public HttpStatus getStatus() { return status; }
}
