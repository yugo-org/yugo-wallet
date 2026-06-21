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
    @Min(value = 10, message = "Minimum hold is NPR 10")
    @Max(value = 5000, message = "Maximum hold is NPR 5000")
    @Schema(description = "Amount in NPR to lock for travel. Must be ≤ available balance.", example = "150", minimum = "10", maximum = "5000")
    private BigDecimal amount;

    @Schema(description = "Hold validity in hours. Default 24h.", example = "24", defaultValue = "24")
    private int validityHours = 24;
}
