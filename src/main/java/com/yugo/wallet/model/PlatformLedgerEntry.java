package com.yugo.wallet.model;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "platform_ledger")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlatformLedgerEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "tx_ref", nullable = false)
    private UUID txRef;

    @Column(name = "account_type", nullable = false, length = 20)
    private String accountType;  // PASSENGER | OPERATOR | PLATFORM

    @Column(name = "account_id")
    private UUID accountId;      // null for PLATFORM

    @Column(name = "entry_type", nullable = false, length = 10)
    private String entryType;    // DEBIT | CREDIT

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "event_type", nullable = false, length = 30)
    private String eventType;    // FARE | SETTLEMENT | REFUND | COMMISSION

    @Column(name = "trip_id")
    private UUID tripId;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
