package com.yugo.wallet.service;

import com.yugo.wallet.exception.InsufficientBalanceException;
import com.yugo.wallet.exception.WalletNotFoundException;
import com.yugo.wallet.model.LedgerEntry;
import com.yugo.wallet.model.Transaction;
import com.yugo.wallet.model.Wallet;
import com.yugo.wallet.model.enums.EntryType;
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

        LedgerEntry entry = LedgerEntry.builder()
                .wallet(wallet)
                .transaction(transaction)
                .amount(amount.negate().toBigInteger().doubleValue()) // debit is negative
                .transaction(transaction)
                .balanceSnapshot(wallet.getBalance().toBigInteger().doubleValue())
                .entryType(EntryType.valueOf("DEBIT"))
                .build();

        ledgerEntriesRepository.save(entry);


        return transactionRepository.save(transaction);

    }

    @Transactional(readOnly = true)
    public BigDecimal getBalance(UUID userId) {
        return walletRepository.findByUserId(userId)
                .map(Wallet::getBalance)
                .orElseThrow(() -> new WalletNotFoundException(userId));
    }

    public List<Transaction> getUserTransactions(UUID userId) {
        Wallet wallet = walletRepository.findByUserId(userId)
                .orElseThrow(() -> new WalletNotFoundException(userId));

        return transactionRepository.findByWallet(wallet);
    }

}
