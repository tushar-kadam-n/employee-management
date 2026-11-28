package com.tushar.employee_management.auth;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountActionTokenRepository extends JpaRepository<AccountActionToken, Long> {
    Optional<AccountActionToken> findByTokenHash(String hash);
    Optional<AccountActionToken> findFirstByAccount_IdAndTypeOrderByCreatedAtDesc(Long accountId, AccountTokenType type);
    List<AccountActionToken> findByAccount_IdAndTypeAndConsumedAtIsNull(Long accountId, AccountTokenType type);
}
