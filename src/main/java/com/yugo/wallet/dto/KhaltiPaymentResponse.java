package com.yugo.wallet.dto;

import lombok.Data;

@Data
public class KhaltiPaymentResponse {
    private String pidx;
    private String payment_url;
    private Long total_amount;
    // Add other response fields as needed
}