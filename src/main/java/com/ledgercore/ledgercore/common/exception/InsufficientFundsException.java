package com.ledgercore.ledgercore.common.exception;

public class InsufficientFundsException  extends RuntimeException{
    public InsufficientFundsException(String message) {
        super(message);
    }
}
