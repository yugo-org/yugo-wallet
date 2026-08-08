package com.yugo.wallet.service;

import com.yugo.wallet.client.TokenServiceClient;
import com.yugo.wallet.dto.*;
import com.yugo.wallet.exception.InsufficientBalanceException;
import com.yugo.wallet.exception.WalletNotFoundException;
import com.yugo.wallet.model.Wallet;
import com.yugo.wallet.model.WalletHold;
import com.yugo.wallet.repository.WalletHoldRepository;
import com.yugo.wallet.repository.WalletRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class WalletHoldService {

    private final WalletRepository walletRepository;
    private final WalletHoldRepository holdRepository;
    private final TokenServiceClient tokenClient;
    private final LedgerService ledgerService;

    @Transactional
    public HoldResponse createHold(UUID userId, BigDecimal amount, int validityHours) {
        Wallet wallet = walletRepository.findByUserIdWithLock(userId)
                .orElseThrow(() -> new WalletNotFoundException(userId));

        // One live ticket per passenger. Several at once locks money in parcels nobody can
        // track, and a conductor scanning one of four tickets cannot tell which is being
        // spent — the passenger sees value disappear from a ticket they were not using.
        boolean alreadyHolding = holdRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .anyMatch(h -> "ACTIVE".equals(h.getStatus()));
        if (alreadyHolding) {
            throw new IllegalStateException(
                    "You already have an active ticket. Use it up or release it before buying another.");
        }

        BigDecimal available = wallet.getBalance().subtract(wallet.getLockedBalance());
        if (available.compareTo(amount) < 0) {
            throw new InsufficientBalanceException(
                    "Available balance " + available + " NPR is less than requested hold " + amount + " NPR");
        }

        Instant expiresAt = Instant.now().plus(validityHours, ChronoUnit.HOURS);

        WalletHold hold = WalletHold.builder()
                .userId(userId)
                .wallet(wallet)
                .lockedAmount(amount)
                .expiresAt(expiresAt)
                .build();
        // saveAndFlush, not save: @CreationTimestamp is only populated at the INSERT, and
        // the response is built in this same transaction — without the flush the ticket
        // comes back with a null issue date, which the printed ticket shows as invalid.
        hold = holdRepository.saveAndFlush(hold);

        wallet.setLockedBalance(wallet.getLockedBalance().add(amount));
        walletRepository.save(wallet);

        String holdToken = null;
        try {
            HoldTokenResponse tokenResp = tokenClient.generateHoldToken(
                    HoldTokenRequest.builder()
                            .userId(userId)
                            .holdId(hold.getHoldId())
                            .lockedAmount(amount)
                            .validityHours(validityHours)
                            .build());
            holdToken = tokenResp.getToken();
        } catch (Exception e) {
            log.warn("yugo-token unavailable, hold created without signed token: {}", e.getMessage());
        }

        return toResponse(hold, holdToken);
    }

    @Transactional
    public HoldSettleResponse settle(UUID holdId, UUID userId, BigDecimal fareNpr,
                                     UUID orgId, UUID ownerUserId) {
        WalletHold hold = holdRepository.findByHoldIdAndUserId(holdId, userId)
                .orElseThrow(() -> new IllegalArgumentException("Hold not found: " + holdId));

        if (!"ACTIVE".equals(hold.getStatus())) {
            throw new IllegalStateException("Hold " + holdId + " is not ACTIVE (status=" + hold.getStatus() + ")");
        }

        BigDecimal remaining = hold.remainingAmount();
        boolean owed = fareNpr.compareTo(remaining) > 0;
        BigDecimal toSettle = owed ? remaining : fareNpr;
        BigDecimal owedAmount = owed ? fareNpr.subtract(remaining) : BigDecimal.ZERO;

        hold.setSettledAmount(hold.getSettledAmount().add(toSettle));

        Wallet wallet = hold.getWallet();
        wallet.setBalance(wallet.getBalance().subtract(toSettle));
        wallet.setLockedBalance(wallet.getLockedBalance().subtract(toSettle));

        if (hold.remainingAmount().compareTo(BigDecimal.ZERO) == 0) {
            hold.setStatus("SETTLED");
            hold.setSettledAt(Instant.now());
        } else if (owed) {
            hold.setStatus("OWED");
        }

        holdRepository.save(hold);
        walletRepository.save(wallet);

        // Write platform ledger entries (passenger debit + operator credit + platform commission)
        try {
            ledgerService.recordFare(userId, orgId, ownerUserId, toSettle, null);
        } catch (Exception e) {
            log.error("Ledger write failed for hold {}: {}", holdId, e.getMessage());
            // Non-fatal: settle succeeded, ledger will need reconciliation
        }

        return HoldSettleResponse.builder()
                .holdId(holdId)
                .fareSettled(toSettle)
                .remainingOnHold(hold.remainingAmount())
                .owed(owed)
                .owedAmount(owedAmount)
                .holdStatus(hold.getStatus())
                .build();
    }

    @Transactional(readOnly = true)
    public HoldResponse getHold(UUID holdId, UUID userId) {
        WalletHold hold = holdRepository.findByHoldIdAndUserId(holdId, userId)
                .orElseThrow(() -> new IllegalArgumentException("Hold not found: " + holdId));
        return toResponse(hold, null);
    }

    /** A passenger's tickets, newest first. The token is not re-issued here. */
    @Transactional(readOnly = true)
    public List<HoldResponse> listHolds(UUID userId) {
        return holdRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(h -> toResponse(h, null))
                .toList();
    }

    /**
     * Cancel a ticket early: whatever value is left returns to the wallet immediately.
     * Already-spent value stays spent. Closing it is the same operation as expiry, so
     * it reuses that path (and the EXPIRED state the schema already allows).
     */
    @Transactional
    public HoldResponse cancelHold(UUID holdId, UUID userId) {
        WalletHold hold = holdRepository.findByHoldIdAndUserId(holdId, userId)
                .orElseThrow(() -> new IllegalArgumentException("Ticket not found: " + holdId));
        if (!"ACTIVE".equals(hold.getStatus())) {
            throw new IllegalStateException("Ticket is already " + hold.getStatus().toLowerCase());
        }
        // Only the unspent part comes back. A ticket half spent on fares returns half —
        // the rest has already been paid to operators and cannot be recalled.
        BigDecimal released = release(hold, "CANCELLED");
        HoldResponse response = toResponse(hold, null);
        response.setReleasedAmount(released);
        return response;
    }

    /** Release remaining locked balance back to available and mark expired. */
    @Transactional
    public void expireHold(WalletHold hold) {
        release(hold, "EXPIRED");
    }

    /**
     * Unlock whatever the ticket did not spend and close it in the given end state.
     * Returns the amount released so the caller can tell the passenger what came back.
     */
    private BigDecimal release(WalletHold hold, String endState) {
        BigDecimal remaining = hold.remainingAmount();
        if (remaining.compareTo(BigDecimal.ZERO) > 0) {
            Wallet wallet = hold.getWallet();
            wallet.setLockedBalance(wallet.getLockedBalance().subtract(remaining));
            walletRepository.save(wallet);
        }
        hold.setStatus(endState);
        hold.setSettledAt(Instant.now());
        holdRepository.save(hold);
        log.info("Hold {} {}, released {} NPR back to available",
                hold.getHoldId(), endState.toLowerCase(), remaining);
        return remaining;
    }

    @Scheduled(fixedDelay = 300_000) // every 5 minutes
    public void expireStaleHolds() {
        List<WalletHold> expired = holdRepository.findExpiredActiveHolds(Instant.now());
        for (WalletHold hold : expired) {
            try {
                expireHold(hold);
            } catch (Exception e) {
                log.error("Failed to expire hold {}: {}", hold.getHoldId(), e.getMessage());
            }
        }
        if (!expired.isEmpty()) {
            log.info("Expired {} stale holds", expired.size());
        }
    }

    /** Admin ticket list: newest first, optionally narrowed by status or passenger. */
    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<HoldResponse> listAllHolds(
            String status, UUID userId, org.springframework.data.domain.Pageable pageable) {
        org.springframework.data.domain.Page<WalletHold> page =
                holdRepository.search(
                        status == null || status.isBlank() ? null : status.toUpperCase(),
                        userId,
                        pageable);
        return page.map(h -> toResponse(h, null));
    }

    private HoldResponse toResponse(WalletHold hold, String token) {
        return HoldResponse.builder()
                .holdId(hold.getHoldId())
                .lockedAmount(hold.getLockedAmount())
                .remainingAmount(hold.remainingAmount())
                .settledAmount(hold.getSettledAmount())
                .status(hold.getStatus())
                .expiresAt(hold.getExpiresAt())
                .createdAt(hold.getCreatedAt())
                .holdToken(token)
                .build();
    }
}
