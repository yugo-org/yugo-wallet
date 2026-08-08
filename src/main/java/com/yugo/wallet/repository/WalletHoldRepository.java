package com.yugo.wallet.repository;

import com.yugo.wallet.model.WalletHold;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WalletHoldRepository extends JpaRepository<WalletHold, UUID> {

    Optional<WalletHold> findByHoldIdAndUserId(UUID holdId, UUID userId);

    /** A passenger's tickets, newest first. */
    List<WalletHold> findByUserIdOrderByCreatedAtDesc(UUID userId);

    @Query("SELECT h FROM WalletHold h WHERE h.status = 'ACTIVE' AND h.expiresAt <= :now")
    List<WalletHold> findExpiredActiveHolds(Instant now);
}
