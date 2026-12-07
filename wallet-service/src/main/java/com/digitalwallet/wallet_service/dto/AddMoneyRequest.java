package com.digitalwallet.wallet_service.dto;

import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class AddMoneyRequest {

    @Positive(message = "Amount must be greater than zero")
    private long amountInPaise;
}