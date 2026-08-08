package com.yugo.wallet.repository;

import com.yugo.wallet.model.PlatformLedgerEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public interface PlatformLedgerRepository extends JpaRepository<PlatformLedgerEntry, UUID>, JpaSpecificationExecutor<PlatformLedgerEntry> {

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM PlatformLedgerEntry e " +
           "WHERE e.accountId = :accountId AND e.accountType = 'OPERATOR' AND e.entryType = 'CREDIT'")
    BigDecimal sumCreditsByAccountId(@Param("accountId") UUID accountId);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM PlatformLedgerEntry e " +
           "WHERE e.accountId = :accountId AND e.accountType = 'OPERATOR' AND e.entryType = 'DEBIT'")
    BigDecimal sumDebitsByAccountId(@Param("accountId") UUID accountId);

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM PlatformLedgerEntry e " +
           "WHERE e.accountType = 'PLATFORM' AND e.entryType = 'CREDIT'")
    BigDecimal sumPlatformRevenue();

    @Query("SELECT COALESCE(SUM(e.amount), 0) FROM PlatformLedgerEntry e " +
           "WHERE e.accountType = 'PLATFORM' AND e.entryType = 'CREDIT' " +
           "AND e.createdAt BETWEEN :from AND :to")
    BigDecimal sumPlatformRevenueBetween(@Param("from") Instant from, @Param("to") Instant to);
}
