package com.tushar.employee_management.auth;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AccountActionTokenRepository extends JpaRepository<AccountActionToken, Long> {
    Optional<AccountActionToken> findByTokenHash(String hash);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from AccountActionToken t where t.tokenHash = :hash")
    Optional<AccountActionToken> findByTokenHashForUpdate(@Param("hash") String hash);
    Optional<AccountActionToken> findFirstByAccount_IdAndTypeOrderByCreatedAtDesc(Long accountId, AccountTokenType type);
    List<AccountActionToken> findByAccount_IdAndTypeAndConsumedAtIsNull(Long accountId, AccountTokenType type);
}
