package com.yugo.wallet.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.UUID;

@Data
public class HoldSettleRequest {
    @NotNull
    private UUID holdId;
    @NotNull
    private UUID userId;
    @NotNull
    @Min(1)
    private BigDecimal fareNpr;
    /** Client-generated idempotency key (same as client_trip_uuid in yugo-trip) */
    @NotNull
    private UUID clientTripUuid;

    /** Org the fare should be credited to — null for independent operator */
    private UUID orgId;
    /** Set when operator is independent (no org) */
    private UUID ownerUserId;
}
