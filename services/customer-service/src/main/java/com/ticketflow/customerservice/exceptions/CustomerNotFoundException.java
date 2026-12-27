package com.ticketflow.customerservice.exceptions;

public class CustomerNotFoundException extends RuntimeException {

    public CustomerNotFoundException(Long id) {
        super("Customer " + id + " not found");
    }

    public CustomerNotFoundException(String keycloakSubject) {
        super("Customer profile for the authenticated account was not found");
    }
}
