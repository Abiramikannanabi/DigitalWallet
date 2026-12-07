package com.digitalwallet.wallet_service.dto;

import com.digitalwallet.wallet_service.model.TransactionEnums;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class TransferResponse {

    private String transferId;
    private String senderUserId;
    private String receiverUserId;
    private long amountInPaise;
    private TransactionEnums.TransactionStatus status;
    private String message;
}