package com.yugo.wallet.service.external;

import com.yugo.wallet.dto.TransactionDto;
import org.springframework.stereotype.Service;

import java.util.UUID;
import java.math.BigDecimal;
public interface ExternalWalletService {
    TransactionDto initiateTopup(UUID userId, BigDecimal amount, UUID idempotencyKey);
}