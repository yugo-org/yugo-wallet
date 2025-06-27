package com.yugo.wallet.service;


import com.yugo.wallet.exception.WalletNotFoundException;
import com.yugo.wallet.model.Transaction;
import com.yugo.wallet.model.Wallet;
import com.yugo.wallet.repository.TransactionRepository;
import com.yugo.wallet.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.yugo.wallet.model.enums.*;

import java.math.BigDecimal;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class WalletService {
    private final TransactionRepository transactionRepository;
    private final WalletRepository walletRepository;

    @Transactional
    public Transaction debit(UUID userId, BigDecimal amount, String reference) {
        Wallet wallet = walletRepository.findByUserIdWithLock(userId)
                .orElseThrow(() -> new WalletNotFoundException("Wallet not found for user: " + userId));

        if(wallet.getBalance().compareTo(amount) < 0) {
            throw new IllegalArgumentException("Insufficient balance in wallet for user: " + userId);
        }

        wallet.setBalance(wallet.getBalance().subtract(amount));
        walletRepository.save(wallet);

        Transaction transaction = Transaction.builder()
                .wallet(wallet)
                .type(TransactionType.FARE)
                .amount(amount)
                .status(TransactionStatus.COMPLETED)
                .referenceId(reference)
                .idempotencyKey(UUID.randomUUID())
                .build();

        return transactionRepository.save(transaction);
    }

    @Transactional(readOnly = true)
    public BigDecimal getBalance(UUID userId) {
        return walletRepository.findByUserId(userId)
                .map(Wallet::getBalance)
                .orElseThrow(() -> new WalletNotFoundException("Wallet not found for user: " + userId));
    }



}
