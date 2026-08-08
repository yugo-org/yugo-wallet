package com.yugo.wallet.service;

import com.yugo.wallet.dto.PlatformLedgerEntryDto;
import com.yugo.wallet.model.OperatorAccount;
import com.yugo.wallet.model.PlatformLedgerEntry;
import com.yugo.wallet.repository.OperatorAccountRepository;
import com.yugo.wallet.repository.PlatformLedgerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class LedgerService {

    private final PlatformLedgerRepository ledgerRepo;
    private final OperatorAccountRepository accountRepo;

    @Value("${platform.commission.rate:0.05}")
    private BigDecimal commissionRate;

    @Transactional(readOnly = true)
    public Page<PlatformLedgerEntryDto> getEntries(
            String accountType, UUID accountId, String eventType,
            String entryType, UUID tripId, Instant from, Instant to,
            Pageable pageable) {
        Specification<PlatformLedgerEntry> spec = Specification.where(null);

        if (accountType != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("accountType"), accountType));
        }
        if (accountId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("accountId"), accountId));
        }
        if (eventType != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("eventType"), eventType));
        }
        if (entryType != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("entryType"), entryType));
        }
        if (tripId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("tripId"), tripId));
        }
        if (from != null) {
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), from));
        }
        if (to != null) {
            spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(root.get("createdAt"), to));
        }

        return ledgerRepo.findAll(spec, pageable)
                .map(this::toDto);
    }

    /**
     * Look up an operator account WITHOUT creating one. Reads (earnings screens, ledger
     * lists) must never write — resolveOperatorAccountId inserted an empty account on
     * every page load for anyone who wasn't the org owner.
     */
    @Transactional(readOnly = true)
    public UUID findOperatorAccountId(UUID orgId, UUID ownerUserId) {
        if (orgId != null) {
            return accountRepo.findByOrgId(orgId).map(OperatorAccount::getId).orElse(null);
        }
        if (ownerUserId != null) {
            return accountRepo.findByOwnerUserId(ownerUserId).map(OperatorAccount::getId).orElse(null);
        }
        return null;
    }

    /** Earnings totals for an operator account: what came in, what went out, and the net. */
    @Transactional(readOnly = true)
    public java.util.Map<String, Object> getOperatorSummary(UUID accountId) {
        BigDecimal credits = accountId == null ? BigDecimal.ZERO
                : nullToZero(ledgerRepo.sumCreditsByAccountId(accountId));
        BigDecimal debits = accountId == null ? BigDecimal.ZERO
                : nullToZero(ledgerRepo.sumDebitsByAccountId(accountId));
        java.util.Map<String, Object> out = new java.util.LinkedHashMap<>();
        out.put("totalCredits", credits);
        out.put("totalDebits", debits);
        out.put("net", credits.subtract(debits));
        out.put("balance", credits.subtract(debits));
        out.put("currency", "NPR");
        out.put("accountType", "OPERATOR");
        return out;
    }

    private static BigDecimal nullToZero(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    /** Creates the account if missing — only for write paths (recording a fare). */
    public UUID resolveOperatorAccountId(UUID orgId, UUID ownerUserId) {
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

    private PlatformLedgerEntryDto toDto(PlatformLedgerEntry e) {
        return PlatformLedgerEntryDto.builder()
                .id(e.getId())
                .txRef(e.getTxRef())
                .accountType(e.getAccountType())
                .accountId(e.getAccountId())
                .entryType(e.getEntryType())
                .amount(e.getAmount())
                .eventType(e.getEventType())
                .tripId(e.getTripId())
                .createdAt(e.getCreatedAt())
                .build();
    }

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
    public BigDecimal getOperatorBalance(UUID accountId) {
        if (accountId == null) return BigDecimal.ZERO;
        return ledgerRepo.sumCreditsByAccountId(accountId);
    }

    @Transactional(readOnly = true)
    public BigDecimal getPlatformRevenue() {
        return ledgerRepo.sumPlatformRevenue();
    }

    @Transactional(readOnly = true)
    public BigDecimal getPlatformRevenueBetween(Instant from, Instant to) {
        return ledgerRepo.sumPlatformRevenueBetween(from, to);
    }
}
