package com.tushar.employee_management.auth;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SecurityAuditService {
    private final SecurityAuditEventRepository events;
    public SecurityAuditService(SecurityAuditEventRepository events) { this.events = events; }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void record(String action, String actorEmail, String target) {
        events.save(new SecurityAuditEvent(action, actorEmail, target));
    }
}
