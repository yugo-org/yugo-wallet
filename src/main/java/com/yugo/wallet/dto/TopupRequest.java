package com.yugo.wallet.dto;

import lombok.Data;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

@Data
public class TopupRequest {
    @NotNull
    @DecimalMin(value = "100.00", message = "Minimum topup amount is 100 NPR")
    private BigDecimal amount;

    /** Where to send the client after payment: a web URL or a mobile deep link (e.g. yugo://wallet-result). Optional. */
    private String returnUrl;
}