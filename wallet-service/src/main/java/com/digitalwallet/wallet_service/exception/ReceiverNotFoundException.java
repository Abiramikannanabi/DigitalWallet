package com.digitalwallet.wallet_service.exception;

public class ReceiverNotFoundException extends RuntimeException {

    public ReceiverNotFoundException(String email) {
        super("Receiver not found: " + email);
    }
}