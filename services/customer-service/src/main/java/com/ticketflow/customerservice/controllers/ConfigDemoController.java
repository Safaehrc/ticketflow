package com.ticketflow.customerservice.controllers;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RefreshScope
public class ConfigDemoController {

    private final AtomicReference<String> message;

    public ConfigDemoController(@Value("${ticketflow.message:message local par defaut}") String message) {
        this.message = new AtomicReference<>(message);
    }

    @GetMapping("/api/config/message")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, String> message() {
        return Map.of("message", message.get());
    }

    @PutMapping("/api/config/message")
    @PreAuthorize("hasRole('ADMIN')")
    public Map<String, String> updateMessage(@RequestBody Map<String, String> request) {
        String value = request.get("message");
        if (value == null || value.trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le message est obligatoire");
        }
        String normalized = value.trim();
        message.set(normalized);
        return Map.of("message", normalized);
    }
}