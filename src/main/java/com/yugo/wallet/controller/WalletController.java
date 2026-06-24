package com.yugo.wallet.controller;

import com.yugo.common.dto.wallet.LedgerEntryDTO;
import com.yugo.common.dto.wallet.WalletDTO;
import com.yugo.wallet.dto.TopupRequest;
import com.yugo.common.dto.wallet.TransactionDto;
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
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/wallets")
@RequiredArgsConstructor
@Tag(name = "Wallet", description = "Passenger wallet balance, top-up, and transaction history. Admin endpoints for ledger and manual deduction.")
public class WalletController {
    private final WalletService walletService;
    private final ExternalWalletService externalWalletService;

    @GetMapping
    @Operation(summary = "List all wallets", description = "Returns all user wallets. ADMIN only.", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<List<WalletDTO>> getAllWallets(){
        List<WalletDTO> walletDTOs = walletService.getAllWallets();
        return ResponseEntity.ok(walletDTOs);
    }

    @GetMapping("/{userId}")
    @Operation(summary = "Get wallet by user ID", description = "Returns wallet details for a specific user. ADMIN only.", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<WalletDTO> getWalletByUserId(@PathVariable UUID userId) {
        WalletDTO walletDTO = walletService.getWalletByUserId(userId);
        if (walletDTO == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(walletDTO);
    }

    @GetMapping("/transactions/user")
    @Operation(
        summary = "Get my transactions",
        description = "Returns transaction history for the authenticated passenger.",
        security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<List<TransactionDto>> getTransactionsByUserId(
            @RequestHeader("X-User-ID") UUID userId) {
        return ResponseEntity.ok(
                walletService.getUserTransactions(userId)
                        .stream()
                        .map(transaction -> TransactionMapper.toDto(transaction, null))
                        .toList()
        );
    }

    @GetMapping("/transactions")
    @Operation(summary = "List all transactions", description = "Returns all transactions across all users. ADMIN only.", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<List<TransactionDto>> getAllTransactions(){
        List<TransactionDto> transactions = walletService.getAllTransactions();
        return ResponseEntity.ok(transactions);
    }

    @GetMapping("/balance")
    @Operation(
        summary = "Get wallet balance",
        description = "Returns current balance and currency for the authenticated passenger.",
        security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<WalletBalanceResponse> getBalance(
            @RequestHeader("X-User-ID") UUID userId) {
        return ResponseEntity.ok(
                new WalletBalanceResponse(
                        walletService.getBalance(userId),
                        "NPR"
                )
        );
    }

    @PostMapping("/topup")
    @Operation(
        summary = "Top up wallet",
        description = "Initiates a payment gateway top-up for the authenticated passenger. Returns a payment URL to redirect to.",
        security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<TransactionDto> initiateTopup(
            @Valid @RequestBody TopupRequest request,
            @RequestHeader("X-User-ID") UUID userId,
            @RequestHeader("Idempotency-Key") UUID idempotencyKey) {
        return ResponseEntity.ok(
                externalWalletService.initiateTopup(userId, request.getAmount(), idempotencyKey)
        );
    }

    @PostMapping("/deduct")
    @Operation(
        summary = "Manual deduct from wallet",
        description = "Directly deducts an amount from a user's wallet. Used for fare collection on trip end. ADMIN/system use.",
        security = @SecurityRequirement(name = "bearerAuth")
    )
    public ResponseEntity<TransactionDto> deduct(
            @RequestHeader("X-User-ID") UUID userId,
            @RequestParam BigDecimal amount,
            @RequestParam(required = false) String reference) {

        Transaction transaction = walletService.debit(userId, amount, reference);
        return ResponseEntity.ok(
                TransactionDto.builder()
                        .id(transaction.getId())
                        .amount(transaction.getAmount())
                        .status(transaction.getStatus())
                        .type(transaction.getType())
                        .createdAt(transaction.getCreatedAt())
                        .paymentUrl(null)
                        .build()
        );
    }

    @PostMapping("/admin/refund")
    @Operation(summary = "Issue refund to user wallet",
               description = "Credits amount back to user wallet. ADMIN only.",
               security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<TransactionDto> refund(
            @RequestParam UUID userId,
            @RequestParam BigDecimal amount,
            @RequestParam String reason) {
        Transaction tx = walletService.refund(userId, amount, reason);
        return ResponseEntity.ok(TransactionDto.builder()
                .id(tx.getId())
                .amount(tx.getAmount())
                .status(tx.getStatus())
                .type(tx.getType())
                .createdAt(tx.getCreatedAt())
                .build());
    }

    @GetMapping("/ledgers")
    @Operation(summary = "Get all ledger entries", description = "Returns full double-entry ledger. ADMIN only.", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<List<LedgerEntryDTO>> getAllLedgerEntries() {
        List<LedgerEntryDTO> ledgerEntries = walletService.getAllLedgerEntries()
                .stream()
                .map(entry -> LedgerEntryDTO.builder()
                        .id(entry.getId())
                        .transactionId(entry.getTransactionId())
                        .balanceSnapshot(entry.getBalanceSnapshot())
                        .entryType(entry.getEntryType())
                        .createdAt(entry.getCreatedAt())
                        .build())
                .toList();

        return ResponseEntity.ok(ledgerEntries);
    }
}
