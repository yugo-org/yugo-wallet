package com.yugo.wallet.repository;

import com.yugo.wallet.model.PlatformLedgerEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public interface PlatformLedgerRepository extends JpaRepository<PlatformLedgerEntry, UUID> {

    @Query("""
        SELECT e FROM PlatformLedgerEntry e
        WHERE (:accountType IS NULL OR e.accountType = :accountType)
          AND (:accountId   IS NULL OR e.accountId   = :accountId)
          AND (:eventType   IS NULL OR e.eventType   = :eventType)
          AND (:entryType   IS NULL OR e.entryType   = :entryType)
          AND (:tripId      IS NULL OR e.tripId      = :tripId)
          AND (:from        IS NULL OR e.createdAt  >= :from)
          AND (:to          IS NULL OR e.createdAt  <= :to)
        """)
    Page<PlatformLedgerEntry> findFiltered(
            @Param("accountType") String accountType,
            @Param("accountId")   UUID accountId,
            @Param("eventType")   String eventType,
            @Param("entryType")   String entryType,
            @Param("tripId")      UUID tripId,
            @Param("from")        Instant from,
            @Param("to")          Instant to,
            Pageable pageable);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM PlatformLedgerEntry e " +
           "WHERE e.accountId = :accountId AND e.accountType = 'OPERATOR' AND e.entryType = 'CREDIT'")
    BigDecimal sumCreditsByAccountId(@Param("accountId") UUID accountId);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM PlatformLedgerEntry e " +
           "WHERE e.accountType = 'PLATFORM' AND e.entryType = 'CREDIT'")
    BigDecimal sumPlatformRevenue();

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM PlatformLedgerEntry e " +
           "WHERE e.accountType = 'PLATFORM' AND e.entryType = 'CREDIT' " +
           "AND e.createdAt BETWEEN :from AND :to")
    BigDecimal sumPlatformRevenueBetween(@Param("from") Instant from, @Param("to") Instant to);
}
