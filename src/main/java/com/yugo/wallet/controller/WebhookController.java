package com.yugo.wallet.controller;

import com.yugo.wallet.dto.KhaltiWebhookPayload;
import com.yugo.common.enums.TransactionStatus;
import com.yugo.wallet.service.TransactionService;
import com.yugo.wallet.utils.SignatureVerifier;
import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/webhook")
@RequiredArgsConstructor
@Hidden
public class WebhookController {

    private final TransactionService transactionService;
    private final SignatureVerifier signatureVerifier;

    /**
     * ✅ GET webhook handler with signature verification
     */
    @GetMapping("/khalti")
    public ResponseEntity<String> handleKhaltiGetWebhook(
            @RequestParam String pidx,
            @RequestParam String status,
            @RequestParam long amount,
            @RequestParam("purchase_order_id") String purchaseOrderId,
            @RequestHeader(value = "X-Khalti-Signature", required = false) String signature) {

        // Construct a raw payload string (must match Khalti's format)
        String payload = String.format("pidx=%s&status=%s&amount=%d&purchase_order_id=%s",
                pidx, status, amount, purchaseOrderId);

        if (signature != null && !signatureVerifier.isValid(payload, signature)) {
            return ResponseEntity.status(403).body("Invalid signature");
        }

        // Process webhook
        KhaltiWebhookPayload payloadObj = new KhaltiWebhookPayload();
        payloadObj.setPidx(pidx);
        payloadObj.setStatus(TransactionStatus.fromKhaltiStatus(status));
        payloadObj.setAmount(amount);
        payloadObj.setPurchase_order_id(purchaseOrderId);

        transactionService.processKhaltiWebhook(payloadObj);

        String htmlResponse = """
            <html><head><title>Payment Status</title></head>
            <body style="font-family: Arial, sans-serif; text-align: center; padding: 50px;">
                <h1>Payment Update Received</h1>
                <p>Status: <strong>%s</strong></p>
                <p>Transaction ID: %s</p>
                <p>Amount: NPR %.2f</p>
                <p>You may now close this page.</p>
            </body></html>
        """.formatted(status.toUpperCase(), pidx, amount / 100.0);

        return ResponseEntity.ok(htmlResponse);
    }

    /**
     * 🧪 Manual test hook (POST)
     */
    @PostMapping("/khalti")
    public ResponseEntity<String> handleKhaltiPostWebhook(
            @RequestBody KhaltiWebhookPayload payload,
            @RequestHeader(value = "X-Khalti-Signature", required = false) String signature) {

        if (signature != null) {
            // Convert JSON to raw string for signature validation
            String rawPayload = String.format("pidx=%s&status=%s&amount=%d&purchase_order_id=%s",
                    payload.getPidx(),
                    payload.getStatus().name(),
                    payload.getAmount(),
                    payload.getPurchase_order_id());

            if (!signatureVerifier.isValid(rawPayload, signature)) {
                return ResponseEntity.status(403).body("Invalid signature");
            }
        }

        transactionService.processKhaltiWebhook(payload);
        return ResponseEntity.ok("Processed (POST)");
    }
}
