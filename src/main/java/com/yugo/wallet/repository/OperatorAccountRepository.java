package com.yugo.wallet.repository;

import com.yugo.wallet.model.OperatorAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface OperatorAccountRepository extends JpaRepository<OperatorAccount, UUID> {
    Optional<OperatorAccount> findByOrgId(UUID orgId);
    Optional<OperatorAccount> findByOwnerUserId(UUID ownerUserId);
    boolean existsByOrgId(UUID orgId);
    boolean existsByOwnerUserId(UUID ownerUserId);
}
