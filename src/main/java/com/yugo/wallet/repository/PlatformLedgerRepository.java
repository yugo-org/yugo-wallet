package com.yugo.wallet.repository;

import com.yugo.wallet.model.PlatformLedgerEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface PlatformLedgerRepository extends JpaRepository<PlatformLedgerEntry, UUID> {

    List<PlatformLedgerEntry> findByAccountIdAndAccountTypeOrderByCreatedAtDesc(UUID accountId, String accountType);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM PlatformLedgerEntry e " +
           "WHERE e.accountId = :accountId AND e.accountType = 'OPERATOR' AND e.entryType = 'CREDIT'")
    BigDecimal sumCreditsByAccountId(UUID accountId);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM PlatformLedgerEntry e " +
           "WHERE e.accountType = 'PLATFORM' AND e.entryType = 'CREDIT'")
    BigDecimal sumPlatformRevenue();

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM PlatformLedgerEntry e " +
           "WHERE e.accountType = 'PLATFORM' AND e.entryType = 'CREDIT' " +
           "AND e.createdAt BETWEEN :from AND :to")
    BigDecimal sumPlatformRevenueBetween(Instant from, Instant to);

    List<PlatformLedgerEntry> findByAccountTypeAndEntryTypeOrderByCreatedAtDesc(String accountType, String entryType);
}
