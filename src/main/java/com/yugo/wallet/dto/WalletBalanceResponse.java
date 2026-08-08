package com.yugo.wallet.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class WalletBalanceResponse {
    private BigDecimal balance;
    private String currency;
    /** Value reserved by active tickets. */
    private BigDecimal lockedBalance;
    /** balance − lockedBalance: what can still be spent or locked. */
    private BigDecimal availableBalance;
}