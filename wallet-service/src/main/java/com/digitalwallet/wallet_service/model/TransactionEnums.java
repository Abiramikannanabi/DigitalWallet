package com.digitalwallet.wallet_service.model;

public class TransactionEnums {

    public enum TransactionType {
        CREDIT,
        DEBIT
    }

    public enum TransactionStatus {
        PENDING,
        SUCCESS,
        FAILED
    }
}