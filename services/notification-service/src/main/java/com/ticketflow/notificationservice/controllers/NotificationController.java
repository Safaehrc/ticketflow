package com.ticketflow.notificationservice.controllers;

import com.ticketflow.notificationservice.dto.PageResponse;
import com.ticketflow.notificationservice.entities.NotificationChannel;
import com.ticketflow.notificationservice.entities.NotificationLog;
import com.ticketflow.notificationservice.entities.NotificationStatus;
import com.ticketflow.notificationservice.repos.NotificationLogRepo;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * API REST d'administration des notifications.
 * <p>
 * Endpoints disponibles :
 * <ul>
 *   <li>GET  /api/notifications              — liste toutes les notifications</li>
 *   <li>GET  /api/notifications/{id}         — récupère une notification par ID</li>
 *   <li>GET  /api/notifications/event/{eventId} — récupère par eventId (déduplication)</li>
 * </ul>
 * </p>
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationLogRepo repo;

    public NotificationController(NotificationLogRepo repo) {
        this.repo = repo;
    }

    /** Liste toutes les notifications enregistrées. */
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<NotificationLog> findAll(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) NotificationStatus status,
            @RequestParam(required = false) NotificationChannel channel,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        String normalizedQuery = q == null || q.isBlank() ? null : q.trim();
        Page<NotificationLog> result = repo.search(normalizedQuery, status, channel,
                PageRequest.of(safePage, safeSize));
        return new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CLIENT')")
    public List<NotificationLog> findMine(@AuthenticationPrincipal Jwt jwt) {
        return repo.findAllByOwnerSubject(jwt.getSubject());
    }

    /** Récupère une notification par son ID interne. */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('CLIENT', 'ADMIN')")
    public ResponseEntity<NotificationLog> findById(
            @PathVariable Long id, @AuthenticationPrincipal Jwt jwt, Authentication authentication) {
        return (isAdmin(authentication)
                ? repo.findById(id)
                : repo.findByIdAndOwnerSubject(id, jwt.getSubject()))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /** Récupère une notification par son eventId (UUID de l'événement de domaine). */
    @GetMapping("/event/{eventId}")
    @PreAuthorize("hasAnyRole('CLIENT', 'ADMIN')")
    public ResponseEntity<NotificationLog> findByEventId(
            @PathVariable String eventId, @AuthenticationPrincipal Jwt jwt, Authentication authentication) {
        return (isAdmin(authentication)
                ? repo.findByEventId(eventId)
                : repo.findByEventIdAndOwnerSubject(eventId, jwt.getSubject()))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
    }
}
