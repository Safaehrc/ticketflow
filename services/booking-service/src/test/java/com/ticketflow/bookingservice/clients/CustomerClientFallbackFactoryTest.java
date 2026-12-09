package com.ticketflow.bookingservice.clients;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ticketflow.bookingservice.exceptions.CustomerServiceUnavailableException;
import org.junit.jupiter.api.Test;

class CustomerClientFallbackFactoryTest {

    @Test
    void fallbackSurfacesControlledUnavailableExceptionAndPreservesCause() {
        IllegalStateException cause = new IllegalStateException("connection refused");
        CustomerClient fallback = new CustomerClientFallbackFactory().create(cause);

        assertThatThrownBy(() -> fallback.getCurrentCustomer("Bearer token"))
                .isInstanceOf(CustomerServiceUnavailableException.class)
                .hasMessage("Customer service is currently unavailable")
                .hasCause(cause);
    }
}
