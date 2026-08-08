package com.yugo.wallet.controller;

import com.yugo.wallet.dto.HoldRequest;
import com.yugo.wallet.dto.HoldResponse;
import com.yugo.wallet.dto.HoldSettleRequest;
import com.yugo.wallet.dto.HoldSettleResponse;
import com.yugo.wallet.service.WalletHoldService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/wallet/holds")
@RequiredArgsConstructor
@Tag(name = "Wallet Holds", description = "Pre-committed travel funds for offline boarding. Passenger locks funds once online, rides without internet.")
public class WalletHoldController {

    private final WalletHoldService holdService;

    @PostMapping
    @Operation(
        summary = "Create a travel hold",
        description = """
            Lock funds for offline travel. Immediately moves the requested amount from
            available balance to LOCKED state. Returns an ECDSA-signed hold token the
            passenger stores locally and presents to the conductor (QR or NFC) without
            needing internet at boarding time.

            Rejects if `available balance < requested amount` — no debt is created.
            Hold expires after `validityHours` (default 24h); unused locked funds are
            released back automatically.
            """,
        security = @SecurityRequirement(name = "bearerAuth")
    )
    @ResponseStatus(HttpStatus.CREATED)
    public HoldResponse createHold(
            @RequestHeader("X-User-Id") UUID userId,
            @Valid @RequestBody HoldRequest request) {
        return holdService.createHold(userId, request.getAmount(), request.getValidityHours());
    }

    @GetMapping
    @Operation(
        summary = "My tickets",
        description = "All tickets for the passenger, newest first, with remaining value and status.",
        security = @SecurityRequirement(name = "bearerAuth")
    )
    public java.util.List<HoldResponse> listHolds(@RequestHeader("X-User-Id") UUID userId) {
        return holdService.listHolds(userId);
    }

    @GetMapping("/all")
    @Operation(
        summary = "All tickets (admin)",
        description = "Every ticket across passengers, newest first — for support and audit.",
        security = @SecurityRequirement(name = "bearerAuth")
    )
    @org.springframework.security.access.prepost.PreAuthorize(
            "hasAnyRole('ADMIN','ORG_OWNER','ORG_MANAGER')")
    public org.springframework.data.domain.Page<HoldResponse> listAllHolds(
            @org.springframework.web.bind.annotation.RequestParam(required = false) String status,
            @org.springframework.web.bind.annotation.RequestParam(required = false) UUID userId,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "0") int page,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "20") int size) {
        return holdService.listAllHolds(status, userId,
                org.springframework.data.domain.PageRequest.of(page, Math.min(size, 100)));
    }

    @PostMapping("/{holdId}/cancel")
    @Operation(
        summary = "Cancel a ticket",
        description = "Ends the ticket and returns its unused value to the wallet immediately.",
        security = @SecurityRequirement(name = "bearerAuth")
    )
    public HoldResponse cancelHold(
            @RequestHeader("X-User-Id") UUID userId,
            @PathVariable UUID holdId) {
        return holdService.cancelHold(holdId, userId);
    }

    @GetMapping("/{holdId}")
    @Operation(
        summary = "Get hold status",
        description = "Returns current hold status, remaining amount, and settled amount.",
        security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<HoldResponse> getHold(
            @RequestHeader("X-User-Id") UUID userId,
            @PathVariable UUID holdId) {
        return ResponseEntity.ok(holdService.getHold(holdId, userId));
    }

    @PostMapping("/settle")
    @Operation(
        summary = "Settle fare against hold (internal)",
        description = "Called by yugo-trip batch sync to deduct a fare from the hold. Idempotent via clientTripUuid.",
        hidden = true
    )
    public ResponseEntity<HoldSettleResponse> settle(@Valid @RequestBody HoldSettleRequest request) {
        return ResponseEntity.ok(
                holdService.settle(request.getHoldId(), request.getUserId(), request.getFareNpr(),
                        request.getOrgId(), request.getOwnerUserId()));
    }
}
