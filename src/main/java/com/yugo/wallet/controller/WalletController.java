package com.yugo.wallet.controller;

import com.yugo.wallet.dto.TopupRequest;
import com.yugo.wallet.dto.TransactionDto;
import com.yugo.wallet.dto.WalletBalanceResponse;
import com.yugo.wallet.service.WalletService;
import com.yugo.wallet.service.external.ExternalWalletService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


import java.util.UUID;


@RestController
@RequestMapping("/api/wallet")
@RequiredArgsConstructor
public class WalletController {
    private final WalletService walletService;
    private final ExternalWalletService externalWalletService;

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
}