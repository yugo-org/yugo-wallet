package com.yugo.wallet.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
@Builder
public class HoldSettleResponse {
    private UUID holdId;
    private BigDecimal fareSettled;
    private BigDecimal remainingOnHold;
    /** true if fare exceeded remaining hold — trip marked OWED */
    private boolean owed;
    private BigDecimal owedAmount;
    private String holdStatus;
}
