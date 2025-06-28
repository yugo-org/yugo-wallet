package com.yugo.wallet.dto;

import com.yugo.wallet.model.enums.TransactionStatus;
import lombok.Data;

@Data
public class KhaltiWebhookPayload {
    private String pidx;
    private String transaction_id;
    private long amount;
    private TransactionStatus status;
    private String purchase_order_id; // Contains user ID
    private String mobile;
    private String transaction_date;
}