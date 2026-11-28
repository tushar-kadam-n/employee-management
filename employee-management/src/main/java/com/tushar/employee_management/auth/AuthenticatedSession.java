package com.tushar.employee_management.auth;

public record AuthenticatedSession(LoginResponse login, String refreshToken) {}
