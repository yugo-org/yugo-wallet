package com.yugo.wallet.controller;
import com.yugo.wallet.dto.*;
import com.yugo.wallet.service.WalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.yugo.wallet.service.TransactionService;

// src/main/java/com/yugo/wallet/controller/WebhookController.java
@RestController
@RequestMapping("/api/webhook")
@RequiredArgsConstructor
public class WebhookController {
    private final TransactionService transactionService;

    @PostMapping("/khalti")
    public ResponseEntity<Void> handleKhaltiWebhook(
            @RequestBody KhaltiWebhookPayload payload,
            @RequestHeader("X-Khalti-Signature") String signature) {

        // Add signature verification here (see note below)
        transactionService.processKhaltiWebhook(payload);
        return ResponseEntity.ok().build();
    }
}