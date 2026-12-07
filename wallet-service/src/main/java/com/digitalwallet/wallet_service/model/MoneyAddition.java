package com.digitalwallet.wallet_service.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Document(collection = "money_additions")
public class MoneyAddition {

    @Id
    private String id;

    @Indexed(unique = true)
    private String idempotencyKey;

    private String userId;

    private long amountInPaise;

    private Instant createdAt;
}