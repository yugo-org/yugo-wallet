package com.yugo.wallet.service.external;

import com.yugo.wallet.config.WalletProperties;
import com.yugo.wallet.dto.KhaltiPaymentRequest;
import com.yugo.wallet.dto.KhaltiPaymentResponse;
import com.yugo.common.dto.wallet.TransactionDto;
import com.yugo.wallet.mapper.TransactionMapper;
import com.yugo.wallet.model.Transaction;
import com.yugo.common.enums.TransactionStatus;
import com.yugo.common.enums.TransactionType;
import com.yugo.wallet.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import com.yugo.wallet.model.Wallet;
import com.yugo.wallet.repository.WalletRepository;

import java.math.BigDecimal;
import java.util.UUID;

@Service
//@Profile("sandbox")
@RequiredArgsConstructor
public class KhaltiService implements ExternalWalletService {
    private final RestTemplate restTemplate;
    private final WalletProperties properties;
    private final TransactionRepository transactionRepository;
    private final WalletRepository walletRepository;

    @Override
    public TransactionDto initiateTopup(UUID userId, BigDecimal amount, UUID idempotencyKey, String returnUrl) {
        KhaltiPaymentRequest request = KhaltiPaymentRequest.builder()
                .return_url(properties.getCallbackUrl()) // e.g. http://localhost:3000/payment-result
                .website_url("http://localhost:3000")    // <- required dummy value for test
                .purchase_order_id(userId.toString())
                .purchase_order_name("Yugo Wallet Topup") // <- required by Khalti
                .amount(amount.multiply(BigDecimal.valueOf(100)).longValue()) // in paisa
                .build();

        // First get or create the wallet
        Wallet wallet = walletRepository.findByUserId(userId)
                .orElseGet(() -> walletRepository.save(
                        Wallet.builder()
                                .userId(userId)
                                .balance(BigDecimal.ZERO)
                                .currency("NPR")
                                .version(0) // initial version
                                // other required fields
                                .build()
                ));

        HttpHeaders headers = new HttpHeaders();
        headers.set("Authorization", "Key " + properties.getSecretKey());
        headers.setContentType(MediaType.APPLICATION_JSON);

        ResponseEntity<KhaltiPaymentResponse> response = restTemplate.exchange(
                properties.getBaseUrl() + "/epayment/initiate/",
                HttpMethod.POST,
                new HttpEntity<>(request, headers),
                KhaltiPaymentResponse.class
        );

        assert response.getBody() != null;
        // Remember where to bounce the client after payment (web URL or mobile deep link).
        java.util.Map<String, Object> metadata = new java.util.HashMap<>();
        if (returnUrl != null && !returnUrl.isBlank()) {
            metadata.put("returnUrl", returnUrl);
        }
        Transaction transaction = transactionRepository.save(
                Transaction.builder()
                        .wallet(wallet)
                        .idempotencyKey(idempotencyKey)
                        .type(TransactionType.TOPUP)
                        .amount(amount)
                        .status(TransactionStatus.PENDING)
                        .externalId(response.getBody().getPidx())
                        .paymentUrl(response.getBody().getPayment_url())
                        .metadata(metadata)
                        .build()
        );

        return TransactionMapper.toDto(transaction);
    }
}