package com.ticketflow.ticket.clients;

public record BookingAccessResponse(
        String bookingReference,
        String status,
        int quantity,
        String customerSubject) {
}
