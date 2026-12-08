package com.tushar.employee_management.employee;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;

class GlobalExceptionHandlerTests {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void authenticationFailuresReturnSafeUnauthorizedMessage() {
        Map<String, String> response = handler.handleAuthenticationFailure(
                new BadCredentialsException("secret internal detail"));

        assertEquals("Authentication is required or the credentials are invalid.", response.get("message"));
        assertFalse(response.get("message").contains("secret internal detail"));
    }

    @Test
    void integrityErrorsDoNotExposeDatabaseDetails() {
        Map<String, String> response = handler.handleConflict(
                new org.springframework.dao.DataIntegrityViolationException("secret SQL details"));

        assertEquals("The operation conflicts with existing records", response.get("message"));
        assertFalse(response.get("message").contains("secret SQL details"));
    }
}
