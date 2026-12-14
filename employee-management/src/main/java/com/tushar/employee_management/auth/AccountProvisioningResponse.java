package com.tushar.employee_management.auth;

public record AccountProvisioningResponse(AccountResponse account, boolean setupEmailSent, String message) {}
