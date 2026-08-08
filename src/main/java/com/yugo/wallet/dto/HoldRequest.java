package com.yugo.wallet.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Schema(name = "HoldRequest", description = "Lock funds for offline travel. Amount is immediately reserved from available balance.")
public class HoldRequest {

    @NotNull
    @Min(value = 100, message = "Minimum ticket is NPR 100")
    @Max(value = 5000, message = "Maximum hold is NPR 5000")
    @Schema(description = "Amount in NPR to lock for travel. Must be ≤ available balance.", example = "100", minimum = "100", maximum = "5000")
    private BigDecimal amount;

    /**
     * Capped at 24h deliberately. The hold is issued as a signed token that spends wallet
     * money with the phone offline, so a long-lived one is a long-lived bearer credential.
     * Enforced here rather than only in the app, since the app is not the only caller.
     */
    @Min(value = 1, message = "Ticket must be valid for at least 1 hour")
    @Max(value = 24, message = "Ticket may be valid for at most 24 hours")
    @Schema(description = "Hold validity in hours, 1 to 24. Default 24h.",
            example = "24", defaultValue = "24", minimum = "1", maximum = "24")
    private int validityHours = 24;
}
