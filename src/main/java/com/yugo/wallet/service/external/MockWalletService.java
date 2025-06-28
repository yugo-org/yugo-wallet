package com.yugo.wallet.service.external;

import com.yugo.wallet.dto.TransactionDto;
import com.yugo.wallet.model.Transaction;
import com.yugo.wallet.model.enums.TransactionStatus;
import com.yugo.wallet.model.enums.TransactionType;
import com.yugo.wallet.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.UUID;

@Profile("mock")
@Service
@RequiredArgsConstructor
public class MockWalletService implements ExternalWalletService {

    private final TransactionRepository transactionRepository;

    @Override
    public TransactionDto initiateTopup(UUID userId, BigDecimal amount, UUID idempotencyKey) {
        Transaction transaction = Transaction.builder()
                .idempotencyKey(idempotencyKey)
                .type(TransactionType.TOPUP)
                .amount(amount)
                .status(TransactionStatus.COMPLETED)
                .build();

        transactionRepository.save(transaction);

        return TransactionDto.builder()
                .id(transaction.getId())
                .amount(amount)
                .status(TransactionStatus.COMPLETED)
                .build();
    }
}