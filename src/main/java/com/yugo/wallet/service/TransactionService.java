package com.yugo.wallet.service;

import com.yugo.wallet.dto.KhaltiWebhookPayload;
import com.yugo.wallet.exception.TransactionNotFoundException;
import com.yugo.wallet.model.Transaction;
import com.yugo.wallet.model.enums.TransactionStatus;
import com.yugo.wallet.repository.TransactionRepository;
import com.yugo.wallet.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final WalletRepository walletRepository;

    @Transactional
    public Transaction createTransaction(Transaction transaction) {
        if (transaction.getIdempotencyKey() != null &&
                transactionRepository.existsByIdempotencyKey(transaction.getIdempotencyKey())) {
            return transactionRepository.findByIdempotencyKey(transaction.getIdempotencyKey())
                    .orElseThrow(() -> new IllegalStateException("Idempotency conflict"));
        }
        return transactionRepository.save(transaction);
    }

    @Transactional
    public void processKhaltiWebhook(KhaltiWebhookPayload payload) {
        transactionRepository.findByExternalId(payload.getPidx())
                .ifPresentOrElse(
                        transaction -> {
                            TransactionStatus status = payload.getStatus() == TransactionStatus.COMPLETED
                                    ? TransactionStatus.COMPLETED
                                    : TransactionStatus.FAILED;

                            transaction.setStatus(status);
                            transactionRepository.save(transaction);

                            if (status == TransactionStatus.COMPLETED) {
                                walletRepository.findByUserId(UUID.fromString(payload.getPurchase_order_id()))
                                        .ifPresent(wallet -> {
                                            wallet.setBalance(wallet.getBalance().add(transaction.getAmount()));
                                            walletRepository.save(wallet);
                                            log.info("Updated wallet balance for transaction: {}", transaction.getId());
                                        });
                            }
                        },
                        () -> log.warn("Transaction not found for PIDX: {}", payload.getPidx())
                );
    }

    @Transactional(readOnly = true)
    public Transaction getTransaction(UUID transactionId) {
        return transactionRepository.findById(transactionId)
                .orElseThrow(() -> new TransactionNotFoundException(transactionId));
    }

    @Transactional(readOnly = true)
    public Page<Transaction> getWalletTransactions(UUID walletId, Pageable pageable) {
        return transactionRepository.findByWalletId(walletId, pageable);
    }

    @Transactional
    public void updateTransactionStatus(UUID transactionId, TransactionStatus status) {
        transactionRepository.updateTransactionStatus(transactionId, status);
        log.info("Updated transaction {} status to {}", transactionId, status);
    }
}