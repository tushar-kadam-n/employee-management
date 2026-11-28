package com.tushar.employee_management.auth;

import java.time.Instant;
import jakarta.persistence.*;

@Entity
@Table(name = "account_action_token")
public class AccountActionToken {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "account_id", nullable = false)
    private UserAccount account;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32)
    private AccountTokenType type;
    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;
    @Column(nullable = false) private Instant expiresAt;
    private Instant consumedAt;
    @Column(nullable=false) private Instant createdAt;
    @PrePersist void setCreatedAt(){if(createdAt==null)createdAt=Instant.now();}
    protected AccountActionToken() {}
    public AccountActionToken(UserAccount account, AccountTokenType type, String tokenHash, Instant expiresAt) {
        this.account = account; this.type = type; this.tokenHash = tokenHash; this.expiresAt = expiresAt;
    }
    public UserAccount getAccount() { return account; }
    public AccountTokenType getType() { return type; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getConsumedAt() { return consumedAt; }
    public Instant getCreatedAt(){return createdAt;}
    public void consume(Instant now) { consumedAt = now; }
}
