package com.yugo.wallet.exception;

public class InsufficientBalanceException extends RuntimeException {
    public InsufficientBalanceException() {
        super("Insufficient balance in wallet");
    }
    public InsufficientBalanceException(String message) {
        super(message);
    }
}