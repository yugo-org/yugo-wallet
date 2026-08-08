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

    /**
     * Admin ticket search. Both filters are optional — a null means "any", so one query
     * serves the unfiltered list, a status tab, and a single passenger's history.
     */
    @Query("""
        SELECT h FROM WalletHold h
        WHERE (:status IS NULL OR h.status = :status)
          AND (:userId IS NULL OR h.userId = :userId)
        ORDER BY h.createdAt DESC
        """)
    org.springframework.data.domain.Page<WalletHold> search(
            @org.springframework.data.repository.query.Param("status") String status,
            @org.springframework.data.repository.query.Param("userId") UUID userId,
            org.springframework.data.domain.Pageable pageable);
}
