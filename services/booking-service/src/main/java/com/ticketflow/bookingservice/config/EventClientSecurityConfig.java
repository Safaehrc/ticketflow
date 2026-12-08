package com.ticketflow.bookingservice.config;

import feign.RequestInterceptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

@Configuration
public class EventClientSecurityConfig {

    @Bean
    @ConditionalOnMissingBean(JwtDecoder.class)
    JwtDecoder jwtDecoder(
            @Value("${KEYCLOAK_JWK_SET_URI:http://host.docker.internal:8180/realms/ticketflow-realm/protocol/openid-connect/certs}")
            String jwkSetUri) {
        return NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build();
    }

    @Bean
    RequestInterceptor eventServiceAuthorizationInterceptor(
            ObjectProvider<ClientRegistrationRepository> registrationRepositories,
            ObjectProvider<OAuth2AuthorizedClientService> authorizedClientServices) {
        return request -> {
            if (request.headers().containsKey(HttpHeaders.AUTHORIZATION)) {
                return;
            }

            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
                request.header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + jwtAuthentication.getToken().getTokenValue());
                return;
            }

            ClientRegistrationRepository registrations = registrationRepositories.getIfAvailable();
            OAuth2AuthorizedClientService authorizedClients = authorizedClientServices.getIfAvailable();
            if (registrations == null || authorizedClients == null) {
                throw new IllegalStateException(
                        "Keycloak service-client credentials are required for background event-service calls");
            }
            AuthorizedClientServiceOAuth2AuthorizedClientManager eventServiceAuthorizedClientManager =
                    new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, authorizedClients);
            eventServiceAuthorizedClientManager.setAuthorizedClientProvider(
                    OAuth2AuthorizedClientProviderBuilder.builder().clientCredentials().build());
            OAuth2AuthorizeRequest authorizeRequest = OAuth2AuthorizeRequest
                    .withClientRegistrationId("event-service-client")
                    .principal("booking-service")
                    .build();
            OAuth2AuthorizedClient client = eventServiceAuthorizedClientManager.authorize(authorizeRequest);
            if (client == null) {
                throw new IllegalStateException("Could not obtain a Keycloak token for event-service");
            }
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + client.getAccessToken().getTokenValue());
        };
    }
}
