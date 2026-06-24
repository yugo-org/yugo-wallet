package com.yugo.wallet.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "operator_accounts")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperatorAccount {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "org_id", unique = true)
    private UUID orgId;

    @Column(name = "owner_user_id", unique = true)
    private UUID ownerUserId;

    @Column(name = "created_at", updatable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}
