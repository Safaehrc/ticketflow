package com.ticketflow.apigateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class PaymentRouteConfig {

    @Bean
    RouteLocator paymentRoute(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("payment-service-api", route -> route
                        .path("/api/v1/payments/**")
                        .uri("lb://payment-service"))
                .route("ticket-service-api", route -> route
                        .path("/api/v1/tickets/**")
                        .uri("lb://ticket-service"))
                .route("event-service-api", route -> route
                        .path("/api/v1/events/**")
                        .uri("lb://event-service"))
                .route("booking-service-api", route -> route
                        .path("/api/v1/bookings/**", "/api/v1/me/bookings/**")
                        .uri("lb://booking-service"))
                .build();
    }
}
