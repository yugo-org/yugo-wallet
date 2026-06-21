package com.yugo.wallet.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
public class HoldTokenRequest {
    private UUID userId;
    private UUID holdId;
    private BigDecimal lockedAmount;
    private int validityHours;
}
