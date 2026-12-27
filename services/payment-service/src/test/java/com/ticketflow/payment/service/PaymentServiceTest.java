package com.ticketflow.payment.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ticketflow.payment.clients.BookingClient;
import com.ticketflow.payment.clients.BookingPaymentInfo;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    BookingClient bookingClient;

    @InjectMocks
    PaymentService paymentService;

    @Test
    void derivesTheDemoAmountFromTheOwnedBooking() {
        when(bookingClient.getByReference("BK-123"))
                .thenReturn(new BookingPaymentInfo("client-1", new BigDecimal("125.00"), "PENDING_PAYMENT"));

        var result = paymentService.simulatePayment("BK-123");

        assertEquals("BK-123", result.bookingReference());
        assertEquals(new BigDecimal("125.00"), result.amount());
        assertEquals("MAD", result.currency());
        assertEquals("SIMULATED", result.status());
        assertEquals("DEMO", result.mode());
        verify(bookingClient).getByReference("BK-123");
    }

    @Test
    void rejectsBookingsThatAreNotAwaitingPayment() {
        when(bookingClient.getByReference("BK-123"))
                .thenReturn(new BookingPaymentInfo("client-1", new BigDecimal("125.00"), "CONFIRMED"));

        assertThrows(ResponseStatusException.class, () -> paymentService.simulatePayment("BK-123"));
    }

    @Test
    void rejectsBookingsWithoutAValidAmount() {
        when(bookingClient.getByReference("BK-123"))
                .thenReturn(new BookingPaymentInfo("client-1", BigDecimal.ZERO, "PENDING_PAYMENT"));

        assertThrows(ResponseStatusException.class, () -> paymentService.simulatePayment("BK-123"));
    }
}
