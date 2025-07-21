package com.yugo.wallet.service.external;

import com.yugo.common.dto.wallet.TransactionDto;

import java.util.UUID;
import java.math.BigDecimal;
public interface ExternalWalletService {
    TransactionDto initiateTopup(UUID userId, BigDecimal amount, UUID idempotencyKey);
}