package com.yugo.wallet.service.external;

import com.yugo.common.dto.wallet.TransactionDto;

import java.util.UUID;
import java.math.BigDecimal;
public interface ExternalWalletService {
    /**
     * @param returnUrl where the payment provider should send the client back after payment
     *                  (a web URL or a mobile deep link); may be null.
     */
    TransactionDto initiateTopup(UUID userId, BigDecimal amount, UUID idempotencyKey, String returnUrl);
}