package com.yugo.wallet.repository;

import com.yugo.wallet.model.LedgerEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public interface LedgerEntriesRepository extends JpaRepository<LedgerEntry, UUID> {
    Page<LedgerEntry> findByWalletId(UUID walletId, Pageable pageable);
}
