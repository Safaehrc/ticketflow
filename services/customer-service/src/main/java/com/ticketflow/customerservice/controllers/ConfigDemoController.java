package com.ticketflow.customerservice.controllers;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RefreshScope
public class ConfigDemoController {

    private final String message;

    public ConfigDemoController(@Value("${ticketflow.message:message local par defaut}") String message) {
        this.message = message;
    }

    @GetMapping("/api/config/message")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, String> message() {
        return Map.of("message", message);
    }
}