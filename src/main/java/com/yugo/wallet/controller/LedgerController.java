package com.yugo.wallet.controller;

import com.yugo.wallet.model.PlatformLedgerEntry;
import com.yugo.wallet.service.LedgerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/ledger")
@RequiredArgsConstructor
@Tag(name = "Platform Ledger", description = "Operator earnings and platform revenue. Org owners see their org; ADMIN sees platform totals.")
public class LedgerController {

    private final LedgerService ledgerService;

    // ── Operator balance / transactions ──────────────────────────────────────

    @GetMapping("/operator/balance")
    @Operation(summary = "Operator balance",
               description = "Total fare credits earned. Pass orgId for org fleet, ownerUserId for independent operator.",
               security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<Map<String, Object>> getOperatorBalance(
            @RequestParam(required = false) UUID orgId,
            @RequestParam(required = false) UUID ownerUserId) {
        BigDecimal balance = ledgerService.getOperatorBalance(orgId, ownerUserId);
        return ResponseEntity.ok(Map.of("balance", balance, "currency", "NPR"));
    }

    @GetMapping("/operator/transactions")
    @Operation(summary = "Operator transaction history",
               description = "Fare credit ledger entries for the operator account.",
               security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<List<PlatformLedgerEntry>> getOperatorTransactions(
            @RequestParam(required = false) UUID orgId,
            @RequestParam(required = false) UUID ownerUserId) {
        return ResponseEntity.ok(ledgerService.getOperatorTransactions(orgId, ownerUserId));
    }

    // ── Platform (ADMIN) ─────────────────────────────────────────────────────

    @GetMapping("/platform/summary")
    @Operation(summary = "Platform revenue summary (ADMIN)",
               description = "Total platform commission collected across all fares.",
               security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<Map<String, Object>> getPlatformSummary() {
        BigDecimal total = ledgerService.getPlatformRevenue();
        return ResponseEntity.ok(Map.of("totalRevenue", total, "currency", "NPR"));
    }

    @GetMapping("/platform/transactions")
    @Operation(summary = "Platform commission entries (ADMIN)",
               security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<List<PlatformLedgerEntry>> getPlatformTransactions() {
        return ResponseEntity.ok(ledgerService.getPlatformTransactions());
    }
}
