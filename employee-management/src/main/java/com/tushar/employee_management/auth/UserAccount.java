package com.tushar.employee_management.auth;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import com.tushar.employee_management.employee.Employee;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "user_account")
public class UserAccount {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 190)
    private String email;

    @Column(length = 150)
    private String displayName;

    @Column(nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserRole role;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    private LocalDateTime lastLoginAt;

    private Long tokenVersion = 0L;

    @Column(name = "email_verified")
    private Boolean emailVerified = true;

    @Column(name = "setup_required")
    private Boolean setupRequired = false;

    @Column(name = "mobile_verified")
    private Boolean mobileVerified = false;

    @Column(name = "phone_number", length = 40)
    private String phoneNumber;

    @Column(name = "pending_phone_number", length = 40)
    private String pendingPhoneNumber;

    @Column(name = "profile_image_path", length = 500)
    private String profileImagePath;

    @Column(name="failed_login_attempts")
    private Integer failedLoginAttempts = 0;
    @Column(name="locked_until")
    private LocalDateTime lockedUntil;

    public UserAccount() {}

    @PrePersist
    void setCreatedAt() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (role == null) role = UserRole.EMPLOYEE;
        if (emailVerified == null) emailVerified = true;
        if (mobileVerified == null) mobileVerified = false;
        if (tokenVersion == null) tokenVersion = 0L;
    }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public UserRole getRole() { return role; }
    public void setRole(UserRole role) { this.role = role; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getLastLoginAt() { return lastLoginAt; }
    public void setLastLoginAt(LocalDateTime lastLoginAt) { this.lastLoginAt = lastLoginAt; }
    public long getTokenVersion() { return tokenVersion == null ? 0L : tokenVersion; }
    public void invalidateTokens() { tokenVersion = getTokenVersion() + 1; }
    public boolean isEmailVerified() { return !Boolean.FALSE.equals(emailVerified); }
    public void setEmailVerified(boolean emailVerified) { this.emailVerified = emailVerified; }
    public boolean isSetupRequired() { return Boolean.TRUE.equals(setupRequired); }
    public void setSetupRequired(boolean setupRequired) { this.setupRequired = setupRequired; }
    public boolean isMobileVerified() { return Boolean.TRUE.equals(mobileVerified); }
    public void setMobileVerified(boolean mobileVerified) { this.mobileVerified = mobileVerified; }
    public String getPhoneNumber() { return phoneNumber; }
    public void setPhoneNumber(String phoneNumber) { this.phoneNumber = phoneNumber; }
    public String getPendingPhoneNumber() { return pendingPhoneNumber; }
    public void setPendingPhoneNumber(String pendingPhoneNumber) { this.pendingPhoneNumber = pendingPhoneNumber; }
    public String getProfileImagePath() { return profileImagePath; }
    public void setProfileImagePath(String profileImagePath) { this.profileImagePath = profileImagePath; }
    public boolean isLocked() { return lockedUntil != null && lockedUntil.isAfter(LocalDateTime.now()); }
    public void recordFailedLogin() { failedLoginAttempts = (failedLoginAttempts == null ? 0 : failedLoginAttempts) + 1; if (failedLoginAttempts >= 5) { lockedUntil = LocalDateTime.now().plus(15, ChronoUnit.MINUTES); failedLoginAttempts = 0; } }
    public void clearFailedLogins() { failedLoginAttempts = 0; lockedUntil = null; }
}
