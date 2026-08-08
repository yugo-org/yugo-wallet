package com.yugo.wallet.service;

import com.yugo.common.dto.auth.UserResponse;
import com.yugo.common.dto.wallet.LedgerEntryDTO;
import com.yugo.common.dto.wallet.TransactionDto;
import com.yugo.common.dto.wallet.TransactionSummaryDto;
import com.yugo.common.dto.wallet.WalletDTO;
import com.yugo.common.dto.wallet.WalletSummaryDto;
import com.yugo.wallet.client.AuthServiceClient;
import com.yugo.wallet.exception.TransactionNotFoundException;
import com.yugo.wallet.mapper.TransactionMapper;
import com.yugo.common.enums.EntryType;
import com.yugo.wallet.exception.InsufficientBalanceException;
import com.yugo.wallet.exception.WalletNotFoundException;
import com.yugo.wallet.model.LedgerEntry;
import com.yugo.wallet.model.Transaction;
import com.yugo.wallet.model.Wallet;
import com.yugo.wallet.repository.LedgerEntriesRepository;
import com.yugo.wallet.repository.TransactionRepository;
import com.yugo.wallet.repository.WalletRepository;
import com.yugo.common.enums.TransactionType;
import com.yugo.common.enums.TransactionStatus;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class WalletService {

    private final TransactionRepository transactionRepository;
    private final WalletRepository walletRepository;
    private final LedgerEntriesRepository ledgerEntriesRepository;
    private final AuthServiceClient authServiceClient;

    @Transactional
    public Transaction debit(UUID userId, BigDecimal amount, String reference) {
        return debit(userId, amount, reference, null);
    }

    /**
     * Charge a wallet. When an idempotency key is supplied (the trip id), a repeat of the
     * same charge returns the original transaction instead of taking the money twice —
     * tap-out retries after a network blip used to double-charge the passenger.
     */
    @Transactional
    public Transaction debit(UUID userId, BigDecimal amount, String reference, UUID idempotencyKey) {
        if (idempotencyKey != null) {
            var existing = transactionRepository.findByIdempotencyKey(idempotencyKey);
            if (existing.isPresent()) {
                log.info("Debit {} already applied for key {}, returning original",
                        amount, idempotencyKey);
                return existing.get();
            }
        }
        Wallet wallet = walletRepository.findByUserIdWithLock(userId)
                .orElseThrow(() -> new WalletNotFoundException(userId));

        if (wallet.getBalance().compareTo(amount) < 0) {
            throw new InsufficientBalanceException();
        }

        // Deduct balance
        wallet.setBalance(wallet.getBalance().subtract(amount));
        wallet.setVersion(wallet.getVersion() + 1); // optimistic lock version bump
        walletRepository.save(wallet);

        // Create transaction record
        Transaction transaction = Transaction.builder()
                .wallet(wallet)
                .amount(amount)
                .type(TransactionType.FARE)
                .status(TransactionStatus.COMPLETED)
                .referenceId(reference)
                .idempotencyKey(idempotencyKey != null ? idempotencyKey : UUID.randomUUID())
                .build();

        // Save transaction first
        transaction = transactionRepository.save(transaction);

        LedgerEntry entry = LedgerEntry.builder()
                .wallet(wallet)
                .transaction(transaction)
                .amount(amount) // debit is negative
                .balanceSnapshot(wallet.getBalance())
                .entryType(EntryType.DEBIT)
                .build();

        ledgerEntriesRepository.save(entry);

        return transaction;
    }

    @Transactional(readOnly = true)
    public BigDecimal getBalance(UUID userId) {
        return walletRepository.findByUserId(userId)
                .map(Wallet::getBalance)
                .orElseThrow(() -> new WalletNotFoundException(userId));
    }

    /** Balance plus what tickets have reserved, so the app can show spendable money. */
    /**
     * A passenger's wallet, created on first use.
     *
     * Wallets were only ever created by a Khalti top-up, so a freshly registered rider had
     * none: opening the app showed "wallet not found" instead of NPR 0.00, and an operator
     * could not credit them either. A wallet is one row per user with a zero balance —
     * there is nothing to decide, so there is no reason to make the rider earn it.
     */
    @Transactional
    protected Wallet getOrCreateWallet(UUID userId) {
        return walletRepository.findByUserId(userId)
                .orElseGet(() -> walletRepository.save(Wallet.builder()
                        .userId(userId)
                        .balance(BigDecimal.ZERO)
                        .currency("NPR")
                        .version(0)
                        .build()));
    }

    public com.yugo.wallet.dto.WalletBalanceResponse getBalanceSummary(UUID userId) {
        Wallet wallet = getOrCreateWallet(userId);
        BigDecimal locked = wallet.getLockedBalance() != null
                ? wallet.getLockedBalance() : BigDecimal.ZERO;
        return new com.yugo.wallet.dto.WalletBalanceResponse(
                wallet.getBalance(),
                wallet.getCurrency() != null ? wallet.getCurrency() : "NPR",
                locked,
                wallet.getBalance().subtract(locked));
    }

    @Transactional
    public Transaction refund(UUID userId, BigDecimal amount, String reason) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Refund amount must be positive");
        }
        getOrCreateWallet(userId);
        Wallet wallet = walletRepository.findByUserIdWithLock(userId)
                .orElseThrow(() -> new WalletNotFoundException(userId));

        wallet.setBalance(wallet.getBalance().add(amount));
        walletRepository.save(wallet);

        Transaction tx = Transaction.builder()
                .wallet(wallet)
                .amount(amount)
                .type(TransactionType.REFUND)
                .status(TransactionStatus.COMPLETED)
                .referenceId(reason)
                .idempotencyKey(UUID.randomUUID())
                .build();
        tx = transactionRepository.save(tx);

        ledgerEntriesRepository.save(LedgerEntry.builder()
                .wallet(wallet)
                .transaction(tx)
                .amount(amount)
                .balanceSnapshot(wallet.getBalance())
                .entryType(EntryType.CREDIT)
                .build());

        log.info("Refunded {} NPR to user {} — reason: {}", amount, userId, reason);
        return tx;
    }

    public Page<TransactionSummaryDto> getUserTransactions(UUID userId, Pageable pageable) {
        Wallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new WalletNotFoundException(userId));
        return transactionRepository.findByWalletId(wallet.getId(), pageable)
                .map(TransactionMapper::toSummary);
    }

    public TransactionDto getTransactionById(UUID transactionId, UUID userId) {
        Transaction tx = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new TransactionNotFoundException("Transaction not found: " + transactionId));
        // ensure the transaction belongs to the requesting user (unless admin — enforced at controller)
        if (userId != null && !tx.getWallet().getUserId().equals(userId)) {
            throw new org.springframework.security.access.AccessDeniedException("Access denied");
        }
        return TransactionMapper.toDto(tx);
    }

    public Page<WalletSummaryDto> getAllWallets(Pageable pageable) {
        return walletRepository.findAll(pageable).map(w -> {
            String fullName = fetchFullName(w.getUserId());
            return WalletSummaryDto.builder()
                    .id(w.getId())
                    .userId(w.getUserId())
                    .userFullName(fullName)
                    .balance(w.getBalance())
                    .currency(w.getCurrency())
                    .build();
        });
    }

    public Page<TransactionSummaryDto> getAllTransactions(Pageable pageable) {
        return transactionRepository.findAll(pageable).map(TransactionMapper::toSummary);
    }

    public TransactionDto getTransactionByIdAdmin(UUID transactionId) {
        Transaction tx = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new TransactionNotFoundException("Transaction not found: " + transactionId));
        return TransactionMapper.toDto(tx);
    }

    public Page<LedgerEntryDTO> getAllLedgerEntries(Pageable pageable) {
        return ledgerEntriesRepository.findAll(pageable).map(this::toLedgerDto);
    }

    public LedgerEntryDTO getLedgerEntryById(UUID entryId) {
        LedgerEntry entry = ledgerEntriesRepository.findById(entryId)
                .orElseThrow(() -> new IllegalArgumentException("Ledger entry not found: " + entryId));
        return toLedgerDto(entry);
    }

    private LedgerEntryDTO toLedgerDto(LedgerEntry entry) {
        return LedgerEntryDTO.builder()
                .id(entry.getId())
                .walletId(entry.getWallet().getId())
                .transactionId(entry.getTransaction().getId())
                .entryType(entry.getEntryType())
                .amount(entry.getAmount().doubleValue())
                .balanceSnapshot(entry.getBalanceSnapshot().doubleValue())
                .createdAt(entry.getCreatedAt())
                .build();
    }

    public WalletDTO getWalletByUserId(UUID userId) {
        Wallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new WalletNotFoundException(userId));
        UserResponse user = fetchUser(userId);
        return WalletDTO.builder()
                .id(wallet.getId())
                .userId(wallet.getUserId())
                .userFullName(user != null ? user.getFullName() : null)
                .userPhone(user != null ? user.getPhone() : null)
                .userRole(user != null ? user.getRole() : null)
                .balance(wallet.getBalance())
                .lockedBalance(wallet.getLockedBalance())
                .currency(wallet.getCurrency())
                .version(wallet.getVersion())
                .createdAt(wallet.getCreatedAt())
                .updatedAt(wallet.getUpdatedAt())
                .build();
    }

    private String fetchFullName(UUID userId) {
        try {
            UserResponse u = authServiceClient.getUserById(userId);
            return u != null ? u.getFullName() : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private UserResponse fetchUser(UUID userId) {
        try {
            return authServiceClient.getUserById(userId);
        } catch (Exception ignored) {
            return null;
        }
    }
}
