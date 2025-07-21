package com.yugo.wallet.mapper;

import com.yugo.common.dto.wallet.TransactionDto;
import com.yugo.common.enums.TransactionStatus;
import com.yugo.common.enums.TransactionType;
import com.yugo.wallet.model.Transaction;

public class TransactionMapper {

    public static TransactionDto toDto(Transaction transaction, String paymentUrl) {
        return TransactionDto.builder()
                .id(transaction.getId())
                .type(TransactionType.valueOf(transaction.getType().name()))
                .status(TransactionStatus.valueOf(transaction.getStatus().name()))
                .amount(transaction.getAmount())
                .createdAt(transaction.getCreatedAt())
                .paymentUrl(paymentUrl)
                .build();
    }
}
