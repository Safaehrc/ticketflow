package com.ticketflow.bookingservice.clients;

import com.ticketflow.bookingservice.exceptions.CustomerServiceUnavailableException;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class CustomerClientFallbackFactory implements FallbackFactory<CustomerClient> {

    @Override
    public CustomerClient create(Throwable cause) {
        return authorization -> {
            throw new CustomerServiceUnavailableException(cause);
        };
    }
}
