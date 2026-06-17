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
public class WalletController {
    private final WalletService walletService;
    private final ExternalWalletService externalWalletService;

    @GetMapping
    public ResponseEntity<List<WalletDTO>> getAllWallets(){
        List<WalletDTO> walletDTOs = walletService.getAllWallets();
        return ResponseEntity.ok(walletDTOs);
    }
    @GetMapping("/{userId}")
    public ResponseEntity<WalletDTO> getWalletByUserId(@PathVariable UUID userId) {
        WalletDTO walletDTO = walletService.getWalletByUserId(userId);
        if (walletDTO == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(walletDTO);
    }

    @GetMapping("/transactions/user")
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
    public ResponseEntity<List<TransactionDto>> getAllTransactions(){
        List<TransactionDto> transactions = walletService.getAllTransactions();
        return ResponseEntity.ok(transactions);
    }


    @GetMapping("/balance")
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
    public ResponseEntity<TransactionDto> initiateTopup(
            @Valid @RequestBody TopupRequest request,
            @RequestHeader("X-User-ID") UUID userId,
            @RequestHeader("Idempotency-Key") UUID idempotencyKey) {
        return ResponseEntity.ok(
                externalWalletService.initiateTopup(userId, request.getAmount(), idempotencyKey)
        );
    }

    @PostMapping("/deduct")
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
                        .paymentUrl(null) // No payment URL for direct debit
                        .build()
        );
    }


    @GetMapping("/ledgers")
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
