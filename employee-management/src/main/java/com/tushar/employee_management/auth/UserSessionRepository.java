package com.tushar.employee_management.auth;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserSessionRepository extends JpaRepository<UserSession, Long> {
    Optional<UserSession> findByRefreshTokenHash(String hash);
    List<UserSession> findByAccount_IdAndRevokedAtIsNull(Long accountId);
}
