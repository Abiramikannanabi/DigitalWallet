package com.digitalwallet.notification_service.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class TransferNotificationEvent {

    private String transferId;

    private String senderUserId;
    private String senderName;

    private String receiverUserId;
    private String receiverName;

    private long amountInPaise;

    private String createdAt;
}