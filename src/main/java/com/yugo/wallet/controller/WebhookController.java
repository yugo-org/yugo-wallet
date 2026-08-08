package com.yugo.wallet.controller;

import com.yugo.wallet.dto.KhaltiWebhookPayload;
import com.yugo.common.enums.TransactionStatus;
import com.yugo.wallet.service.TransactionService;
import com.yugo.wallet.utils.SignatureVerifier;
import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/webhook")
@RequiredArgsConstructor
@Hidden
@Slf4j
public class WebhookController {

    private final TransactionService transactionService;
    private final com.yugo.wallet.service.KhaltiReconciliationService reconciliationService;
    private final SignatureVerifier signatureVerifier;

    @Value("${app.frontend.url:https://web.yugoo.online}")
    private String frontendUrl;

    /**
     * Khalti return URL — browser redirect after payment.
     * No signature from Khalti on browser redirects; we process and redirect to frontend.
     */
    @GetMapping("/khalti")
    public ResponseEntity<Void> handleKhaltiReturn(
            @RequestParam String pidx,
            @RequestParam String status,
            @RequestParam(required = false, defaultValue = "0") long amount,
            @RequestParam(value = "total_amount", required = false, defaultValue = "0") long totalAmount,
            @RequestParam(value = "purchase_order_id", required = false) String purchaseOrderId,
            @RequestParam(value = "transaction_id", required = false) String transactionId) {

        log.info("Khalti return: pidx={}, status={}, purchaseOrderId={}", pidx, status, purchaseOrderId);

        try {
            // The browser hands us `status`, so it is attacker-controlled — crediting on it
            // would let anyone mint balance with ?status=Completed. Ask Khalti instead and
            // use only what they say.
            TransactionStatus verified = reconciliationService.lookupStatus(pidx);
            if (verified == null) {
                log.warn("Khalti lookup unavailable for pidx={}; leaving the payment pending "
                        + "for the reconciliation job", pidx);
            } else {
                KhaltiWebhookPayload payloadObj = new KhaltiWebhookPayload();
                payloadObj.setPidx(pidx);
                payloadObj.setStatus(verified);
                payloadObj.setAmount(totalAmount > 0 ? totalAmount : amount);
                payloadObj.setPurchase_order_id(purchaseOrderId);
                transactionService.processKhaltiWebhook(payloadObj);
            }
        } catch (Exception e) {
            log.warn("Khalti webhook processing failed: {}", e.getMessage());
        }

        // Send the client back where it came from: the mobile deep link or web page
        // stored at initiate; fall back to the web wallet page.
        String returnTarget = transactionService.resolveReturnUrl(pidx)
                .orElse(frontendUrl + "/wallet/topup/result");
        String sep = returnTarget.contains("?") ? "&" : "?";
        String redirectUrl = String.format(
            "%s%sstatus=%s&pidx=%s&amount=%d&purchase_order_id=%s",
            returnTarget,
            sep,
            status.toLowerCase().replace(" ", "_"),
            pidx,
            totalAmount > 0 ? totalAmount : amount,
            purchaseOrderId != null ? purchaseOrderId : ""
        );

        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.LOCATION, redirectUrl);
        return new ResponseEntity<>(headers, HttpStatus.FOUND);
    }

    /**
     * 🧪 Manual test hook (POST)
     */
    @PostMapping("/khalti")
    public ResponseEntity<String> handleKhaltiPostWebhook(
            @RequestBody KhaltiWebhookPayload payload,
            @RequestHeader(value = "X-Khalti-Signature", required = false) String signature) {

        String rawPayload = String.format("pidx=%s&status=%s&amount=%d&purchase_order_id=%s",
                payload.getPidx(),
                payload.getStatus().name(),
                payload.getAmount(),
                payload.getPurchase_order_id());

        if (signature == null || !signatureVerifier.isValid(rawPayload, signature)) {
            return ResponseEntity.status(403).body("Invalid or missing signature");
        }

        transactionService.processKhaltiWebhook(payload);
        return ResponseEntity.ok("Processed (POST)");
    }
}
