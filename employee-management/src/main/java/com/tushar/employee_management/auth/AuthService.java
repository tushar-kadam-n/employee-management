package com.tushar.employee_management.auth;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.tushar.employee_management.employee.Employee;
import com.tushar.employee_management.employee.EmployeeRepository;

@Service
public class AuthService {
    private final UserAccountRepository accounts;
    private final EmployeeRepository employees;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final long ttlSeconds;

    public AuthService(UserAccountRepository accounts, EmployeeRepository employees, PasswordEncoder passwordEncoder,
            JwtEncoder jwtEncoder, @Value("${app.security.jwt.ttl-seconds:900}") long ttlSeconds) {
        this.accounts = accounts;
        this.employees = employees;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.ttlSeconds = ttlSeconds;
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        UserAccount account = accounts.findByEmailIgnoreCase(email).orElse(null);
        if (account == null || !account.isEnabled() || !passwordEncoder.matches(request.password(), account.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password.");
        }

        account.setLastLoginAt(LocalDateTime.now(ZoneOffset.UTC));
        accounts.save(account);
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plusSeconds(ttlSeconds);
        Employee employee = employees.findByUserAccount_Id(account.getId()).orElse(null);
        JwtClaimsSet.Builder claimBuilder = JwtClaimsSet.builder()
                .issuer("employee-management")
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .subject(account.getEmail())
                .claim("roles", List.of(account.getRole().name()))
                .claim("accountId", account.getId())
                .claim("tokenVersion", account.getTokenVersion());
        if (employee != null) claimBuilder.claim("employeeId", employee.getId());
        JwtClaimsSet claims = claimBuilder.build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).keyId("ems-hs256").build(), claims)).getTokenValue();
        return new LoginResponse(token, "Bearer", ttlSeconds, toCurrentUser(account, employee));
    }

    @Transactional(readOnly = true)
    public CurrentUserResponse current(String email) {
        UserAccount account = accounts.findByEmailIgnoreCase(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        Employee employee = employees.findByUserAccount_Id(account.getId()).orElse(null);
        return toCurrentUser(account, employee);
    }

    @Transactional
    public void changePassword(String email, PasswordChangeRequest request) {
        UserAccount account = accounts.findByEmailIgnoreCase(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (!passwordEncoder.matches(request.currentPassword(), account.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect.");
        }
        if (passwordEncoder.matches(request.newPassword(), account.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose a password different from the current one.");
        }
        account.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        account.invalidateTokens();
    }

    @Transactional
    public void logout(String email) {
        UserAccount account = accounts.findByEmailIgnoreCase(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        account.invalidateTokens();
    }

    @Transactional
    public CurrentUserResponse updateProfile(String email, ProfileUpdateRequest request) {
        UserAccount account = accounts.findByEmailIgnoreCase(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        Employee employee = employees.findByUserAccount_Id(account.getId()).orElse(null);
        String fullName = request.fullName().trim().replaceAll("\\s+", " ");
        if (employee == null) {
            account.setDisplayName(fullName);
        } else {
            String[] name = fullName.split(" ", 2);
            employee.setFirstName(name[0]);
            employee.setLastName(name.length > 1 ? name[1] : "");
            employee.setName(fullName);
            employee.setPhoneNumber(blankToNull(request.phoneNumber()));
            employee.setAddress(blankToNull(request.address()));
        }
        return toCurrentUser(account, employee);
    }

    private CurrentUserResponse toCurrentUser(UserAccount account, Employee employee) {
        String name = employee != null ? employee.getName() : account.getDisplayName();
        if (name == null || name.isBlank()) name = account.getEmail().substring(0, account.getEmail().indexOf('@'));
        return new CurrentUserResponse(account.getId(), account.getEmail(), account.getRole(), account.isEnabled(),
                account.getCreatedAt(), account.getLastLoginAt(), employee == null ? null : employee.getId(), name,
                employee == null ? null : employee.getPhoneNumber(), employee == null ? null : employee.getAddress(),
                employee == null ? null : employee.getDepartment(), employee == null ? null : employee.getDesignation(),
                employee == null ? null : employee.getDateOfJoining());
    }

    private String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}
