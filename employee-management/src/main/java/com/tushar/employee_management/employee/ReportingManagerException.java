package com.tushar.employee_management.employee;

import org.springframework.http.HttpStatus;

public class ReportingManagerException extends RuntimeException {
    private final HttpStatus status;

    public ReportingManagerException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() { return status; }
}
