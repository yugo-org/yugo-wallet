package com.yugo.wallet.service;

import com.yugo.wallet.model.OperatorAccount;
import com.yugo.wallet.model.PlatformLedgerEntry;
import com.yugo.wallet.repository.OperatorAccountRepository;
import com.yugo.wallet.repository.PlatformLedgerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class LedgerService {

    private final PlatformLedgerRepository ledgerRepo;
    private final OperatorAccountRepository accountRepo;

    @Value("${platform.commission.rate:0.05}")
    private BigDecimal commissionRate;

    /**
     * Records 3 atomic ledger entries for a fare:
     *   DEBIT  PASSENGER  userId       full fare
     *   CREDIT OPERATOR   operatorId   fare × (1 - commission)
     *   CREDIT PLATFORM   null         fare × commission
     *
     * operatorId is orgId for org vehicles, ownerUserId for independent operators.
     * If both are null (e.g. admin vehicle) only the passenger debit is recorded.
     */
    @Transactional
    public void recordFare(UUID userId, UUID orgId, UUID ownerUserId, BigDecimal fareNpr, UUID tripId) {
        UUID txRef = UUID.randomUUID();

        BigDecimal commission = fareNpr.multiply(commissionRate).setScale(2, RoundingMode.HALF_UP);
        BigDecimal operatorShare = fareNpr.subtract(commission);

        // 1. Debit passenger
        ledgerRepo.save(PlatformLedgerEntry.builder()
                .txRef(txRef)
                .accountType("PASSENGER")
                .accountId(userId)
                .entryType("DEBIT")
                .amount(fareNpr)
                .eventType("FARE")
                .tripId(tripId)
                .build());

        // 2. Credit operator (org or independent)
        UUID operatorAccountId = resolveOperatorAccountId(orgId, ownerUserId);
        if (operatorAccountId != null) {
            ledgerRepo.save(PlatformLedgerEntry.builder()
                    .txRef(txRef)
                    .accountType("OPERATOR")
                    .accountId(operatorAccountId)
                    .entryType("CREDIT")
                    .amount(operatorShare)
                    .eventType("FARE")
                    .tripId(tripId)
                    .build());
        }

        // 3. Credit platform
        ledgerRepo.save(PlatformLedgerEntry.builder()
                .txRef(txRef)
                .accountType("PLATFORM")
                .accountId(null)
                .entryType("CREDIT")
                .amount(commission)
                .eventType("COMMISSION")
                .tripId(tripId)
                .build());

        log.info("Ledger: fare={} NPR, operator={}, platform={}, txRef={}", fareNpr, operatorShare, commission, txRef);
    }

    @Transactional(readOnly = true)
    public BigDecimal getOperatorBalance(UUID orgId, UUID ownerUserId) {
        UUID accountId = resolveOperatorAccountId(orgId, ownerUserId);
        if (accountId == null) return BigDecimal.ZERO;
        return ledgerRepo.sumCreditsByAccountId(accountId);
    }

    @Transactional(readOnly = true)
    public List<PlatformLedgerEntry> getOperatorTransactions(UUID orgId, UUID ownerUserId) {
        UUID accountId = resolveOperatorAccountId(orgId, ownerUserId);
        if (accountId == null) return List.of();
        return ledgerRepo.findByAccountIdAndAccountTypeOrderByCreatedAtDesc(accountId, "OPERATOR");
    }

    @Transactional(readOnly = true)
    public BigDecimal getPlatformRevenue() {
        return ledgerRepo.sumPlatformRevenue();
    }

    @Transactional(readOnly = true)
    public BigDecimal getPlatformRevenueBetween(Instant from, Instant to) {
        return ledgerRepo.sumPlatformRevenueBetween(from, to);
    }

    @Transactional(readOnly = true)
    public List<PlatformLedgerEntry> getPlatformTransactions() {
        return ledgerRepo.findByAccountTypeAndEntryTypeOrderByCreatedAtDesc("PLATFORM", "CREDIT");
    }

    /** Ensure operator account exists, auto-create if missing. Returns accountId or null. */
    private UUID resolveOperatorAccountId(UUID orgId, UUID ownerUserId) {
        if (orgId != null) {
            return accountRepo.findByOrgId(orgId)
                    .orElseGet(() -> accountRepo.save(OperatorAccount.builder().orgId(orgId).build()))
                    .getId();
        }
        if (ownerUserId != null) {
            return accountRepo.findByOwnerUserId(ownerUserId)
                    .orElseGet(() -> accountRepo.save(OperatorAccount.builder().ownerUserId(ownerUserId).build()))
                    .getId();
        }
        return null;
    }
}
