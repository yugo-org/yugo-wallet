package com.yugo.wallet.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.yugo.common.enums.EntryType;
import com.yugo.wallet.config.WalletProperties;
import com.yugo.wallet.dto.KhaltiWebhookPayload;
import com.yugo.wallet.model.LedgerEntry;
import com.yugo.wallet.model.Wallet;
import com.yugo.common.enums.TransactionStatus;

import com.yugo.wallet.repository.LedgerEntriesRepository;
import com.yugo.wallet.repository.TransactionRepository;
import com.yugo.wallet.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.HmacUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;



@Service
@RequiredArgsConstructor
@Slf4j
public class TransactionService {
    private final TransactionRepository transactionRepository;
    private final WalletRepository walletRepository;
    private final WalletProperties properties;
    private final LedgerEntriesRepository ledgerEntriesRepository;

    /** The client return target stored at initiate (web URL or mobile deep link), if any. */
    public java.util.Optional<String> resolveReturnUrl(String pidx) {
        return transactionRepository.findByExternalId(pidx)
                .map(t -> t.getMetadata() == null ? null : t.getMetadata().get("returnUrl"))
                .filter(v -> v instanceof String && !((String) v).isBlank())
                .map(Object::toString);
    }

    @Transactional
    public void processKhaltiWebhook(KhaltiWebhookPayload payload) {
        transactionRepository.findByExternalId(payload.getPidx()).ifPresent(transaction -> {
            // Already settled — don't credit twice on a page refresh or duplicate callback.
            if (transaction.getStatus() == TransactionStatus.COMPLETED) {
                log.info("Transaction {} already COMPLETED, skipping", payload.getPidx());
                return;
            }

            // 1. Update status
            TransactionStatus status = TransactionStatus.fromKhaltiStatus(payload.getStatus().toString());
            transaction.setStatus(status);



            // 2. Handle cancellation
            if (status == TransactionStatus.CANCELLED) {
                log.info("Payment cancelled for transaction {}", payload.getPidx());
                return; // don't update wallet balance
            }

            // 3. Handle successful payment
            if (status == TransactionStatus.COMPLETED) {
                Wallet wallet = transaction.getWallet();
                wallet.setBalance(wallet.getBalance().add(transaction.getAmount()));
                walletRepository.save(wallet);
            }

            // 4. Save updated transaction
            transactionRepository.save(transaction);

            LedgerEntry entry = LedgerEntry.builder()
                    .wallet(transaction.getWallet())
                    .transaction(transaction)
                    .amount(transaction.getAmount())
                    .entryType(status == TransactionStatus.COMPLETED ? EntryType.valueOf("CREDIT") : EntryType.valueOf("DEBIT"))
                    .balanceSnapshot(transaction.getWallet().getBalance())
                    .build();

            ledgerEntriesRepository.save(entry);
        });
    }

}