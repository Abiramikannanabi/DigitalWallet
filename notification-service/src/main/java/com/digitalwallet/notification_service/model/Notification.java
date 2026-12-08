package com.digitalwallet.notification_service.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Document(collection = "notifications")
@CompoundIndex(
        name = "transfer_recipient_unique",
        def = "{'transferId': 1, 'userId': 1}",
        unique = true
)
public class Notification {

    @Id
    private String id;

    private String transferId;

    private String userId;

    private String message;

    private boolean read;

    private Instant createdAt;
}