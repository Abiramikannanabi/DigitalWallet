package com.digitalwallet.wallet_service.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class MonthlySummaryResponse {

    private long totalReceivedInPaise;

    private long totalSentInPaise;

    private long netAmountInPaise;
}