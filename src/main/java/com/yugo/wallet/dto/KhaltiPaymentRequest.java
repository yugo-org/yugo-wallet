package com.yugo.wallet.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class KhaltiPaymentRequest {
    private String return_url;
    private String website_url;           // REQUIRED
    private String purchase_order_id;     // REQUIRED
    private String purchase_order_name;   // REQUIRED
    private Long amount; //REQUIRED
}