package com.yugo.wallet.dto;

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
public class PlatformLedgerEntryDto {
    private UUID id;
    private UUID txRef;
    private String accountType;
    private UUID accountId;
    private String entryType;
    private BigDecimal amount;
    private String eventType;
    private UUID tripId;
    private Instant createdAt;
}
