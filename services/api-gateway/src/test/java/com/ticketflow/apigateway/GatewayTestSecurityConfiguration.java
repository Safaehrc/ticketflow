package com.ticketflow.apigateway;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import reactor.core.publisher.Mono;

@TestConfiguration(proxyBeanMethods = false)
class GatewayTestSecurityConfiguration {

    @Bean
    @Primary
    ReactiveJwtDecoder reactiveJwtDecoder() {
        return token -> Mono.just(Jwt.withTokenValue(token)
                .header("alg", "none")
                .subject("gateway-test")
                .build());
    }
}
