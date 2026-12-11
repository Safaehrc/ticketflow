package com.ticketflow.mcptoolserver.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class BackendClientConfig {

    @Bean
    RestClient eventServiceRestClient(
            @Value("${ticketflow.services.event-service-url}") String baseUrl) {
        return RestClient.builder().baseUrl(baseUrl).build();
    }

    @Bean
    RestClient bookingServiceRestClient(
            @Value("${ticketflow.services.booking-service-url}") String baseUrl) {
        return RestClient.builder().baseUrl(baseUrl).build();
    }
}
