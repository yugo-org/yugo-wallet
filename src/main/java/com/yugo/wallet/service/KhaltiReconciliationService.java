package com.yugo.wallet.service;

import com.yugo.common.enums.TransactionStatus;
import com.yugo.wallet.config.WalletProperties;
import com.yugo.wallet.model.LedgerEntry;
import com.yugo.wallet.model.Transaction;
import com.yugo.wallet.model.Wallet;
import com.yugo.wallet.repository.LedgerEntriesRepository;
import com.yugo.wallet.repository.TransactionRepository;
import com.yugo.wallet.repository.WalletRepository;
import com.yugo.common.enums.EntryType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class KhaltiReconciliationService {

    private final TransactionRepository transactionRepository;
    private final WalletRepository walletRepository;
    private final LedgerEntriesRepository ledgerEntriesRepository;
    private final WalletProperties walletProperties;
    private final RestTemplate restTemplate;

    /** Every 15 minutes: look up transactions stuck in INITIATED for > 10 min. */
    @Scheduled(fixedDelay = 15 * 60 * 1000)
    public void reconcileStaleTransactions() {
        Instant staleBefore = Instant.now().minus(10, ChronoUnit.MINUTES);
        List<Transaction> stale = transactionRepository.findStaleByStatus(TransactionStatus.PENDING, staleBefore);

        if (stale.isEmpty()) return;
        log.info("Reconciliation: {} stale INITIATED transactions to check", stale.size());

        for (Transaction tx : stale) {
            try {
                reconcileOne(tx);
            } catch (Exception e) {
                log.error("Reconciliation failed for tx {}: {}", tx.getId(), e.getMessage());
            }
        }
    }

    @Transactional
    /**
     * Ask Khalti what really happened to a payment. Never trust a status handed to us by
     * a browser redirect — that is the only thing standing between a query parameter and
     * free wallet balance.
     *
     * @return the authoritative status, or null when Khalti could not be reached.
     */
    public TransactionStatus lookupStatus(String pidx) {
        if (pidx == null || pidx.isBlank()) return null;
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.set("Authorization", "Key " + walletProperties.getSecretKey());
            headers.setContentType(MediaType.APPLICATION_JSON);

            ResponseEntity<Map> response = restTemplate.exchange(
                    walletProperties.getBaseUrl() + "/epayment/lookup/",
                    HttpMethod.POST,
                    new HttpEntity<>(Map.of("pidx", pidx), headers),
                    Map.class);

            if (!response.getStatusCode().is2xxSuccessful() || response.getBody() == null) {
                log.warn("Khalti lookup returned {} for pidx={}", response.getStatusCode(), pidx);
                return null;
            }
            return TransactionStatus.fromKhaltiStatus(String.valueOf(response.getBody().get("status")));
        } catch (Exception e) {
            log.warn("Khalti lookup failed for pidx={}: {}", pidx, e.getMessage());
            return null;
        }
    }

    public void reconcileOne(Transaction tx) {
        String pidx = tx.getExternalId();
        if (pidx == null || pidx.isBlank()) return;

        TransactionStatus newStatus = lookupStatus(pidx);
        if (newStatus == null) return;

        if (newStatus == tx.getStatus()) return; // no change

        tx.setStatus(newStatus);
        transactionRepository.save(tx);

        if (newStatus == TransactionStatus.COMPLETED) {
            Wallet wallet = tx.getWallet();
            wallet.setBalance(wallet.getBalance().add(tx.getAmount()));
            walletRepository.save(wallet);

            ledgerEntriesRepository.save(LedgerEntry.builder()
                    .wallet(wallet)
                    .transaction(tx)
                    .amount(tx.getAmount())
                    .entryType(EntryType.CREDIT)
                    .balanceSnapshot(wallet.getBalance())
                    .build());

            log.info("Reconciled tx {} → COMPLETED, credited {} NPR to wallet {}", tx.getId(), tx.getAmount(), wallet.getId());
        } else {
            log.info("Reconciled tx {} → {}", tx.getId(), newStatus);
        }
    }
}
