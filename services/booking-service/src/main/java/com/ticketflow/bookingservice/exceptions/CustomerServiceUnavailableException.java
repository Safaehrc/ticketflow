package com.ticketflow.bookingservice.exceptions;

public class CustomerServiceUnavailableException extends RuntimeException {

    public CustomerServiceUnavailableException(Throwable cause) {
        super("Customer service is currently unavailable", cause);
    }
}
