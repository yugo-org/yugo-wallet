package com.yugo.wallet.controller;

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

import static java.util.stream.Collectors.toList;

@RestController
@RequestMapping("/api/wallet")
@RequiredArgsConstructor
public class WalletController {
    private final WalletService walletService;
    private final ExternalWalletService externalWalletService;

    @GetMapping("/transactions")
    public ResponseEntity<List<TransactionDto>> getTransactions(
            @RequestHeader("X-User-ID") UUID userId) {

        return ResponseEntity.ok(
                walletService.getUserTransactions(userId)
                        .stream()
                        .map(transaction -> TransactionMapper.toDto(transaction, null))
                        .toList()
        );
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
}
