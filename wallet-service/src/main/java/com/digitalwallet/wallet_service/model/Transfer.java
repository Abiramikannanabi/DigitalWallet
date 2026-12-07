package com.digitalwallet.wallet_service.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "transfers")
public class Transfer {

    @Id
    private String id;

    @Indexed(unique = true)
    private String idempotencyKey;

    private String senderUserId;
    private String receiverUserId;

    private long amountInPaise;

    private TransactionEnums.TransactionStatus status;

    private Instant createdAt;
}