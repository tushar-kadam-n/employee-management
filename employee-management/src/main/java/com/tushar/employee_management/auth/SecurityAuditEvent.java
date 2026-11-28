package com.tushar.employee_management.auth;

import java.time.Instant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "security_audit_event")
public class SecurityAuditEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, length = 80) private String action;
    @Column(length = 190) private String actorEmail;
    @Column(length = 190) private String target;
    @Column(nullable = false) private Instant occurredAt;

    protected SecurityAuditEvent() {}
    public SecurityAuditEvent(String action, String actorEmail, String target) {
        this.action = action; this.actorEmail = actorEmail; this.target = target;
    }
    @PrePersist void onCreate() { if (occurredAt == null) occurredAt = Instant.now(); }
}
