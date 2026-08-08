package com.yugo.wallet.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Data
@Builder
public class HoldResponse {
    private UUID holdId;
    private BigDecimal lockedAmount;
    private BigDecimal remainingAmount;
    private BigDecimal settledAmount;
    private String status;
    private Instant expiresAt;
    private Instant createdAt;
    /**
     * What actually went back to the wallet when this ticket ended. Only the unspent part
     * is returned; fares already taken stay taken. Null while the ticket is still active.
     */
    private BigDecimal releasedAmount;
    /** ECDSA-signed JWT from yugo-token — passenger stores and presents at boarding */
    private String holdToken;
}
