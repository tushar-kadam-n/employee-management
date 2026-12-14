package com.tushar.employee_management.employee;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import com.tushar.employee_management.auth.AccountProvisioningException;
import jakarta.validation.ConstraintViolationException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(EmployeeNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String, String> handleEmployeeNotFound(EmployeeNotFoundException exception) {
        return Map.of("message", exception.getMessage());
    }

    @ExceptionHandler(EmployeeValidationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleBusinessValidation(EmployeeValidationException exception) {
        return Map.of("message", exception.getMessage());
    }

    @ExceptionHandler(ReportingManagerException.class)
    public ResponseEntity<Map<String, Object>> handleReportingManager(ReportingManagerException exception) {
        return ResponseEntity.status(exception.getStatus()).body(Map.of(
                "message", exception.getMessage(),
                "field", "reportingManagerId",
                "errors", Map.of("reportingManagerId", exception.getMessage())));
    }

    @ExceptionHandler(AccountProvisioningException.class)
    public ResponseEntity<Map<String, Object>> handleAccountProvisioning(AccountProvisioningException exception) {
        return ResponseEntity.status(exception.getStatus()).body(Map.of(
                "message", exception.getMessage(), "field", exception.getField(),
                "errors", Map.of(exception.getField(), exception.getMessage())));
    }

    @ExceptionHandler({BusinessConflictException.class, DataIntegrityViolationException.class})
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> handleConflict(RuntimeException exception) {
        String message = exception instanceof BusinessConflictException
                ? exception.getMessage()
                : "The operation conflicts with existing records";
        if (message != null && message.toLowerCase(java.util.Locale.ROOT).contains("email")) {
            return Map.of("message", message, "field", "email");
        }
        return Map.of("message", message == null ? "The operation conflicts with existing records" : message);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationErrors(MethodArgumentNotValidException exception) {
        Map<String, String> errors = exception.getBindingResult().getFieldErrors().stream()
                .collect(Collectors.toMap(error -> error.getField(),
                        error -> Optional.ofNullable(error.getDefaultMessage()).orElse("Invalid value"),
                        (first, ignored) -> first, LinkedHashMap::new));
        String firstField = errors.keySet().stream().findFirst().orElse("");
        String message = errors.getOrDefault(firstField, "Validation failed");
        return ResponseEntity.badRequest().body(Map.of(
                "message", message,
                "field", firstField,
                "errors", errors));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleConstraintViolation(ConstraintViolationException exception) {
        String message = exception.getConstraintViolations().stream()
                .map(violation -> violation.getMessage())
                .filter(value -> value != null && !value.isBlank())
                .findFirst()
                .orElse("The request contains an invalid value");
        return Map.of("message", message);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleUnreadableRequest(HttpMessageNotReadableException exception) {
        return Map.of("message", "The request contains an invalid or unsupported value.");
    }

    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public Map<String, String> handleAccessDenied(AccessDeniedException exception) {
        return Map.of("message", "You do not have permission to perform this action.");
    }

    @ExceptionHandler(AuthenticationException.class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    public Map<String, String> handleAuthenticationFailure(AuthenticationException exception) {
        return Map.of("message", "Authentication is required or the credentials are invalid.");
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Map<String, String>> handleResponseStatus(ResponseStatusException exception) {
        HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
        String reason = exception.getReason();
        return ResponseEntity.status(status).body(Map.of(
                "message", reason == null || reason.isBlank() ? status.getReasonPhrase() : reason));
    }

    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Map<String, String> handleUnexpected(Exception exception) {
        return Map.of("message", "An unexpected error occurred. Please try again.");
    }
}
