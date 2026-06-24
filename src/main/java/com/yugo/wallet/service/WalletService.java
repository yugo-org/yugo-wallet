package com.yugo.wallet.service;

import com.yugo.common.dto.wallet.LedgerEntryDTO;
import com.yugo.common.dto.wallet.TransactionDto;
import com.yugo.common.dto.wallet.WalletDTO;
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
import org.springframework.data.crossstore.ChangeSetPersister;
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

    @Transactional
    public Transaction debit(UUID userId, BigDecimal amount, String reference) {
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
                .idempotencyKey(UUID.randomUUID()) // if retry-safe needed later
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

    @Transactional
    public Transaction refund(UUID userId, BigDecimal amount, String reason) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Refund amount must be positive");
        }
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

    public List<Transaction> getUserTransactions(UUID userId) {
        Wallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new WalletNotFoundException(userId));

        return transactionRepository.findByWallet(wallet);
    }

    public List<WalletDTO> getAllWallets() {
        List<Wallet> wallets = walletRepository.findAll();
        return wallets.stream()
                .map(wallet -> WalletDTO.builder()
                        .id(wallet.getId())
                        .userId(wallet.getUserId())
                        .balance(wallet.getBalance())
                        .currency(wallet.getCurrency())
                        .version(wallet.getVersion())
                        .createdAt(wallet.getCreatedAt())
                        .updatedAt(wallet.getUpdatedAt())
                        .build())
                .toList();
    }

    public List<TransactionDto> getAllTransactions() {
        List<Transaction> transactions = transactionRepository.findAll();
        return transactions.stream()
                .map(transaction -> TransactionDto.builder()
                        .id(transaction.getId())
                        .amount(transaction.getAmount())
                        .status(transaction.getStatus())
                        .type(transaction.getType())
                        .createdAt(transaction.getCreatedAt())
                        .paymentUrl(null) // No payment URL for direct debit
                        .build())
                .toList();
    }

    public List<LedgerEntryDTO> getAllLedgerEntries() {
        List<LedgerEntry> entries = ledgerEntriesRepository.findAll();
        return entries.stream()
                .map(entry -> LedgerEntryDTO.builder()
                        .id(entry.getId())
                        .walletId(entry.getWallet().getId())
                        .transactionId(entry.getTransaction().getId())
                        .entryType(entry.getEntryType())
                        .amount(entry.getAmount().doubleValue())
                        .balanceSnapshot(entry.getBalanceSnapshot().doubleValue())
                        .createdAt(entry.getCreatedAt())
                        .build())
                .toList();
    }

    public WalletDTO getWalletByUserId(UUID userId) {
        Wallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new WalletNotFoundException(userId));

        return WalletDTO.builder()
                .id(wallet.getId())
                .userId(wallet.getUserId())
                .balance(wallet.getBalance())
                .currency(wallet.getCurrency())
                .version(wallet.getVersion())
                .createdAt(wallet.getCreatedAt())
                .updatedAt(wallet.getUpdatedAt())
                .build();
    }
}
