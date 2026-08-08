package com.yugo.wallet.controller;

import com.yugo.common.dto.wallet.LedgerEntryDTO;
import com.yugo.common.dto.wallet.TransactionDto;
import com.yugo.common.dto.wallet.TransactionSummaryDto;
import com.yugo.common.dto.wallet.WalletDTO;
import com.yugo.common.dto.wallet.WalletSummaryDto;
import com.yugo.wallet.dto.TopupRequest;
import com.yugo.wallet.dto.WalletBalanceResponse;
import com.yugo.wallet.mapper.TransactionMapper;
import com.yugo.wallet.model.Transaction;
import com.yugo.wallet.service.WalletService;
import com.yugo.wallet.service.external.ExternalWalletService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/wallets")
@RequiredArgsConstructor
@Tag(name = "Wallet", description = "Passenger wallet balance, top-up, and transaction history. Admin endpoints for ledger and manual deduction.")
public class WalletController {
    private final WalletService walletService;
    private final ExternalWalletService externalWalletService;

    @GetMapping
    @Operation(summary = "List all wallets", description = "Paginated summary of all user wallets. ADMIN only.", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<Page<WalletSummaryDto>> getAllWallets(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(walletService.getAllWallets(pageable));
    }

    @GetMapping("/{userId}")
    @Operation(summary = "Get wallet by user ID", description = "Returns wallet details for a specific user. ADMIN only.", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<WalletDTO> getWalletByUserId(@PathVariable UUID userId) {
        WalletDTO dto = walletService.getWalletByUserId(userId);
        return dto != null ? ResponseEntity.ok(dto) : ResponseEntity.notFound().build();
    }

    @GetMapping("/balance")
    @Operation(summary = "Get wallet balance", description = "Returns current balance and currency for the authenticated passenger.", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<WalletBalanceResponse> getBalance(@RequestHeader("X-User-ID") UUID userId) {
        return ResponseEntity.ok(walletService.getBalanceSummary(userId));
    }

    // ── Transactions ─────────────────────────────────────────────────────────

    @GetMapping("/transactions/user")
    @Operation(summary = "My transaction history", description = "Paginated transaction list for the authenticated passenger.", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<Page<TransactionSummaryDto>> getMyTransactions(
            @RequestHeader("X-User-ID") UUID userId,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(walletService.getUserTransactions(userId, pageable));
    }

    @GetMapping("/transactions/user/{transactionId}")
    @Operation(summary = "Get my transaction by ID", description = "Returns full transaction detail for the authenticated passenger.", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<TransactionDto> getMyTransactionById(
            @RequestHeader("X-User-ID") UUID userId,
            @PathVariable UUID transactionId) {
        return ResponseEntity.ok(walletService.getTransactionById(transactionId, userId));
    }

    @GetMapping("/transactions")
    @Operation(summary = "List all transactions", description = "Paginated transactions across all users. ADMIN only.", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<Page<TransactionSummaryDto>> getAllTransactions(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(walletService.getAllTransactions(pageable));
    }

    @GetMapping("/transactions/{transactionId}")
    @Operation(summary = "Get transaction by ID", description = "Returns full transaction detail. ADMIN only.", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<TransactionDto> getTransactionById(@PathVariable UUID transactionId) {
        return ResponseEntity.ok(walletService.getTransactionByIdAdmin(transactionId));
    }

    // ── Top-up ────────────────────────────────────────────────────────────────

    @PostMapping("/topup")
    @Operation(summary = "Top up wallet", description = "Initiates a Khalti payment for the authenticated passenger. Returns payment URL.", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<TransactionDto> initiateTopup(
            @Valid @RequestBody TopupRequest request,
            @RequestHeader("X-User-ID") UUID userId,
            @RequestHeader("Idempotency-Key") UUID idempotencyKey) {
        return ResponseEntity.ok(externalWalletService.initiateTopup(userId, request.getAmount(), idempotencyKey, request.getReturnUrl()));
    }

    // ── Admin operations ──────────────────────────────────────────────────────

    @PostMapping("/deduct")
    @Operation(summary = "Deduct from wallet", description = "Deducts fare from user wallet on trip end. System/ADMIN use.", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<TransactionDto> deduct(
            @RequestHeader("X-User-ID") UUID userId,
            @RequestParam BigDecimal amount,
            @RequestParam(required = false) String reference,
            @RequestParam(required = false) UUID idempotencyKey) {
        Transaction tx = walletService.debit(userId, amount, reference, idempotencyKey);
        return ResponseEntity.ok(TransactionMapper.toDto(tx));
    }

    @PostMapping("/refund")
    @Operation(summary = "Issue refund", description = "Credits amount back to user wallet. ADMIN only.", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<TransactionDto> refund(
            @RequestParam UUID userId,
            @RequestParam BigDecimal amount,
            @RequestParam String reason) {
        Transaction tx = walletService.refund(userId, amount, reason);
        return ResponseEntity.ok(TransactionMapper.toDto(tx));
    }

    // ── Ledger ────────────────────────────────────────────────────────────────

    @GetMapping("/ledgers")
    @Operation(summary = "Get all ledger entries", description = "Paginated double-entry ledger. ADMIN only.", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<Page<LedgerEntryDTO>> getAllLedgerEntries(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return ResponseEntity.ok(walletService.getAllLedgerEntries(pageable));
    }

    @GetMapping("/ledgers/{entryId}")
    @Operation(summary = "Get ledger entry by ID", description = "Returns a single ledger entry. ADMIN only.", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<LedgerEntryDTO> getLedgerEntryById(@PathVariable UUID entryId) {
        return ResponseEntity.ok(walletService.getLedgerEntryById(entryId));
    }
}
