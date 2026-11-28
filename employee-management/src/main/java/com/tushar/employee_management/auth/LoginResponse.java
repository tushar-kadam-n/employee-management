package com.tushar.employee_management.auth;

public record LoginResponse(String accessToken, String tokenType, long expiresIn, CurrentUserResponse user) {}
