package com.yugo.wallet.dto;

import com.yugo.wallet.model.Transaction;

import com.yugo.wallet.model.enums.TransactionStatus;
import com.yugo.wallet.model.enums.TransactionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionDto {
    private UUID id;
    private TransactionType type;
    private BigDecimal amount;
    private TransactionStatus status;
    private Instant createdAt;
    private String paymentUrl; // For Khalti

    public static TransactionDto fromEntity(Transaction transaction, String paymentUrl) {
        return TransactionDto.builder()
                .id(transaction.getId())
                .type(transaction.getType())
                .amount(transaction.getAmount())
                .status(transaction.getStatus())
                .createdAt(transaction.getCreatedAt())
                .paymentUrl(transaction.getPaymentUrl())
                .build();
    }
}