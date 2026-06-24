package com.yugo.wallet.repository;

import com.yugo.wallet.model.Transaction;
import com.yugo.wallet.model.Wallet;
import com.yugo.common.enums.TransactionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, UUID> {

    // Idempotency check
    boolean existsByIdempotencyKey(UUID idempotencyKey);

    // Find by external ID (Khalti transaction ID)
    Optional<Transaction> findByExternalId(String externalId);

    // Find by idempotency key
    Optional<Transaction> findByIdempotencyKey(UUID idempotencyKey);

    // Update transaction status
    @Modifying
    @Query("UPDATE Transaction t SET t.status = :status WHERE t.id = :transactionId")
    void updateTransactionStatus(UUID transactionId, TransactionStatus status);

    // Find transactions by wallet ID with pagination
    Page<Transaction> findByWalletId(UUID walletId, Pageable pageable);
    List<Transaction> findByWallet(Wallet wallet);

    @Query("SELECT t FROM Transaction t WHERE t.status = :status AND t.externalId IS NOT NULL AND t.createdAt < :before")
    List<Transaction> findStaleByStatus(
            @Param("status") TransactionStatus status,
            @Param("before") Instant before);
}