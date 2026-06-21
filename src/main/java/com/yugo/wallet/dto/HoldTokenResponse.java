package com.yugo.wallet.dto;

import lombok.Data;

@Data
public class HoldTokenResponse {
    private String token;
    private long expiresAt;
}
