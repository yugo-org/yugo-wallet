package com.yugo.wallet.model.enums;

//import static sun.security.ssl.Alert.USER_CANCELED;

public enum TransactionStatus {
    PENDING,
    COMPLETED,
    FAILED,
    REVERSED,
    CANCELLED;

    public static TransactionStatus fromKhaltiStatus(String khaltiStatus) {
        return switch (khaltiStatus.toLowerCase()) {
            case "completed" -> COMPLETED;
            case "user canceled" -> CANCELLED;
            default -> FAILED;
        };
    }

}
