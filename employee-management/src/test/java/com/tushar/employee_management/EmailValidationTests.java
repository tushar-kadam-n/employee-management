package com.tushar.employee_management;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.tushar.employee_management.auth.AccountCreateRequest;
import com.tushar.employee_management.auth.EmailRequest;
import com.tushar.employee_management.auth.LoginRequest;
import com.tushar.employee_management.auth.UserRole;
import com.tushar.employee_management.dto.EmployeeRequestDTO;

import jakarta.validation.Validation;

class EmailValidationTests {
    @Test
    void requestEmailsAreTrimmedAndNormalizedBeforeValidation() {
        assertEquals("employee123@northstar.example.test",
                new LoginRequest("  EMPLOYEE123@NORTHSTAR.EXAMPLE.TEST  ", "Valid-password").email());
        assertEquals("first.last@company.co.in", new EmailRequest(" First.Last@Company.Co.In ").email());
        assertEquals("tushar@example.com",
                new AccountCreateRequest(" Tushar@Example.com ", UserRole.EMPLOYEE, null, null).email());

        EmployeeRequestDTO employee = employeeWithEmail("  Tushar@Example.com  ");
        assertEquals("tushar@example.com", employee.email());
        try (var validatorFactory = Validation.buildDefaultValidatorFactory()) {
            assertTrue(validatorFactory.getValidator().validate(employee).isEmpty());
        }
    }

    @Test
    void malformedEmployeeEmailFailsBackendBeanValidation() {
        EmployeeRequestDTO employee = employeeWithEmail("tushar..kadam@example.com");
        try (var validatorFactory = Validation.buildDefaultValidatorFactory()) {
            assertTrue(validatorFactory.getValidator().validate(employee).stream()
                    .anyMatch(violation -> violation.getPropertyPath().toString().equals("email")));
        }
    }

    private EmployeeRequestDTO employeeWithEmail(String email) {
        return new EmployeeRequestDTO("Tushar Kadam", "Tushar", "Kadam", email, null,
                null, null, null, "Engineering", null, null, null, null, null, null, null);
    }
}
