package com.yugo.wallet.mapper;

import com.yugo.common.dto.wallet.TransactionDto;
import com.yugo.common.dto.wallet.TransactionSummaryDto;
import com.yugo.wallet.model.Transaction;

public class TransactionMapper {

    public static TransactionDto toDto(Transaction tx) {
        return TransactionDto.builder()
                .id(tx.getId())
                .walletId(tx.getWallet() != null ? tx.getWallet().getId() : null)
                .type(tx.getType())
                .amount(tx.getAmount())
                .status(tx.getStatus())
                .referenceId(tx.getReferenceId())
                .externalId(tx.getExternalId())
                .paymentUrl(tx.getPaymentUrl())
                .createdAt(tx.getCreatedAt())
                .updatedAt(tx.getUpdatedAt())
                .build();
    }

    public static TransactionSummaryDto toSummary(Transaction tx) {
        return TransactionSummaryDto.builder()
                .id(tx.getId())
                .type(tx.getType())
                .amount(tx.getAmount())
                .status(tx.getStatus())
                .referenceId(tx.getReferenceId())
                .createdAt(tx.getCreatedAt())
                .build();
    }
}
