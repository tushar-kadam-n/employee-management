package com.tushar.employee_management.auth;

import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "user_session")
public class UserSession {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private UserAccount account;
    @Column(nullable = false, unique = true, length = 64)
    private String refreshTokenHash;
    @Column(nullable = false)
    private Instant expiresAt;
    private Instant revokedAt;

    protected UserSession() {}
    public UserSession(UserAccount account, String refreshTokenHash, Instant expiresAt) {
        this.account = account; this.refreshTokenHash = refreshTokenHash; this.expiresAt = expiresAt;
    }
    public Long getId() { return id; }
    public UserAccount getAccount() { return account; }
    public String getRefreshTokenHash() { return refreshTokenHash; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getRevokedAt() { return revokedAt; }
    public void revoke(Instant at) { revokedAt = at; }
    public void rotate(String hash, Instant expires) { refreshTokenHash = hash; expiresAt = expires; }
}
