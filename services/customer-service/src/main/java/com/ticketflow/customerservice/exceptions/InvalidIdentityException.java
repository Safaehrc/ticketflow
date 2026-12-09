package com.ticketflow.customerservice.exceptions;

public class InvalidIdentityException extends RuntimeException {

    public InvalidIdentityException(String message) {
        super(message);
    }
}
