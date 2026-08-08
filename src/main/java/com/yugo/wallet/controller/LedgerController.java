package com.yugo.wallet.controller;

import com.yugo.wallet.dto.PlatformLedgerEntryDto;
import com.yugo.wallet.service.LedgerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/ledger")
@RequiredArgsConstructor
@Tag(name = "Platform Ledger", description = "Unified ledger for fare flow across passenger, operator, and platform accounts.")
public class LedgerController {

    private final LedgerService ledgerService;

    /**
     * Record the fare split for a completed trip: passenger debit + operator credit
     * (org or independent) + platform commission. Called by yugo-trip on tap-out.
     */
    @PostMapping("/record-fare")
    @Operation(summary = "Record a fare split (system)", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<Void> recordFare(
            @RequestParam UUID userId,
            @RequestParam(required = false) UUID orgId,
            @RequestParam(required = false) UUID ownerUserId,
            @RequestParam BigDecimal amount,
            @RequestParam(required = false) UUID tripId) {
        ledgerService.recordFare(userId, orgId, ownerUserId, amount, tripId);
        return ResponseEntity.ok().build();
    }

    /**
     * GET /api/v1/ledger/entries
     *
     * ADMIN    — sees everything; all filters optional.
     * OPERATOR — if no accountId given, auto-resolved to their own operator account.
     *
     * Query params (all optional):
     *   accountType  PASSENGER | OPERATOR | PLATFORM
     *   accountId    UUID — specific account to filter
     *   eventType    FARE | SETTLEMENT | REFUND | COMMISSION
     *   entryType    DEBIT | CREDIT
     *   tripId       UUID
     *   from         ISO-8601 timestamp
     *   to           ISO-8601 timestamp
     *   page, size, sort (standard Spring pageable)
     */
    @GetMapping("/entries")
    @Operation(
        summary = "List ledger entries",
        description = "Paginated and filterable platform ledger. ADMIN sees all. OPERATOR without accountId auto-sees their own entries.",
        security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<Page<PlatformLedgerEntryDto>> getEntries(
            @RequestParam(required = false) String accountType,
            @RequestParam(required = false) UUID accountId,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String entryType,
            @RequestParam(required = false) UUID tripId,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestHeader("X-User-Role") String role,
            @RequestHeader(value = "X-Org-ID", required = false) UUID orgId,
            @RequestHeader(value = "X-User-ID", required = false) UUID userId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

        // Non-admins are ALWAYS scoped to their own account. Honouring a caller-supplied
        // accountId here let anyone read any operator's ledger.
        if (!"ADMIN".equals(role)) {
            accountId = ledgerService.findOperatorAccountId(orgId, userId);
            accountType = "OPERATOR";
            if (accountId == null) {
                return ResponseEntity.ok(org.springframework.data.domain.Page.empty(pageable));
            }
        }

        return ResponseEntity.ok(
                ledgerService.getEntries(accountType, accountId, eventType, entryType, tripId, from, to, pageable)
        );
    }

    @GetMapping("/summary")
    @Operation(
        summary = "Ledger summary",
        description = "Returns balance/revenue totals. OPERATOR gets their earned balance. ADMIN gets platform revenue.",
        security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<Map<String, Object>> getSummary(
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestHeader("X-User-Role") String role,
            @RequestHeader(value = "X-Org-ID", required = false) UUID orgId,
            @RequestHeader(value = "X-User-ID", required = false) UUID userId) {

        if ("ADMIN".equals(role)) {
            BigDecimal revenue = (from != null && to != null)
                    ? ledgerService.getPlatformRevenueBetween(from, to)
                    : ledgerService.getPlatformRevenue();
            return ResponseEntity.ok(Map.of("totalRevenue", revenue, "currency", "NPR", "accountType", "PLATFORM"));
        }

        // Read-only lookup: a summary must never create an account as a side effect.
        UUID accountId = ledgerService.findOperatorAccountId(orgId, userId);
        return ResponseEntity.ok(ledgerService.getOperatorSummary(accountId));
    }
}
