package com.digitalwallet.wallet_service.model;

import com.digitalwallet.wallet_service.dto.TransferNotificationEvent;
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
@Document(collection = "outbox_events")
public class OutboxEvent {

    @Id
    private String id;

    @Indexed(unique = true)
    private String transferId;

    private TransferNotificationEvent event;

    private String status;

    private Instant createdAt;

    private Instant publishedAt;

    private int retryCount;
}