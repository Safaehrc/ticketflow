package com.ticketflow.eventservice.controllers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.ticketflow.eventservice.entities.Event;
import com.ticketflow.eventservice.entities.EventStatus;
import com.ticketflow.eventservice.repos.EventRepo;
import com.ticketflow.eventservice.clients.BookingClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@SpringBootTest
@AutoConfigureMockMvc
@Import(com.ticketflow.eventservice.EventTestSecurityConfiguration.class)
class EventControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    EventRepo repo;

    @MockitoBean
    BookingClient bookingClient;

    @Test
    void listContainsOnlyPublishedEvents() throws Exception {
        mockMvc.perform(get("/api/v1/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[?(@.title == 'Brouillon secret')]").isEmpty());
    }

    @Test
    void filtersByCity() throws Exception {
        mockMvc.perform(get("/api/v1/events").param("city", "Rabat"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].city").value("Rabat"));
    }

    @Test
    void searchesByTitleIgnoringCase() throws Exception {
        mockMvc.perform(get("/api/v1/events").param("q", "JAZZ"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void pageSizeIsCapped() throws Exception {
        mockMvc.perform(get("/api/v1/events").param("size", "1000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(50));
    }

    @Test
    void publishedEventDetailIsReturned() throws Exception {
        Long id = repo.findAll().stream()
                .filter(e -> e.getStatus() == EventStatus.PUBLISHED)
                .map(Event::getId).findFirst().orElseThrow();

        mockMvc.perform(get("/api/v1/events/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.venue.city").exists());
    }

    @Test
    void draftEventIsNeverExposed() throws Exception {
        Long draftId = repo.findAll().stream()
                .filter(e -> e.getStatus() == EventStatus.DRAFT)
                .map(Event::getId).findFirst().orElseThrow();

        mockMvc.perform(get("/api/v1/events/{id}", draftId))
                .andExpect(status().isNotFound());
    }

    @Test
    void unknownEventIsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/events/{id}", 999999))
                .andExpect(status().isNotFound());
    }

    @Test
    void onlyOrganizersCanLoadEventCreationOptions() throws Exception {
        mockMvc.perform(get("/api/v1/events/creation-options")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/events/creation-options")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/events/creation-options")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories.length()").value(3))
                .andExpect(jsonPath("$.venues.length()").value(3))
                .andExpect(jsonPath("$.venues[0].city").exists());
    }

    @Test
    @Transactional
    void onlyOrganizersCanCreateEvents() throws Exception {
        Event existing = repo.findAll().get(0);
        String request = """
                {
                  "title": "Nouvel événement",
                  "summary": "Description courte",
                  "description": "Description détaillée",
                  "startsAt": "2030-06-01T18:00:00Z",
                  "organizer": "Organisateur",
                  "venueId": %d,
                  "categoryId": %d,
                  "ticketTiers": [
                    {"name": "STANDARD", "price": 25.00, "capacity": 100}
                  ]
                }
                """.formatted(existing.getVenue().getId(), existing.getCategory().getId());

        mockMvc.perform(post("/api/v1/events")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/events")
                        .with(jwt().jwt(token -> token.subject("admin-subject"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request.replace("Nouvel événement", "Événement admin")))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/events")
                        .with(jwt().jwt(token -> token.subject("organizer-subject"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Nouvel événement"))
                .andExpect(jsonPath("$.category").exists());

        Long createdId = repo.findAll().stream()
                .filter(event -> event.getTitle().equals("Nouvel événement"))
                .map(Event::getId)
                .findFirst()
                .orElseThrow();
        mockMvc.perform(get("/api/v1/events/{id}/organizer-access", createdId)
                        .with(jwt().jwt(token -> token.subject("organizer-subject"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(true));

        mockMvc.perform(get("/api/v1/events/{id}/organizer-access", createdId)
                        .with(jwt().jwt(token -> token.subject("another-organizer"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(false));

        mockMvc.perform(get("/api/v1/events/{id}/organizer-access", existing.getId())
                        .with(jwt().jwt(token -> token.subject("organizer-subject"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(false));
    }

    @Test
    @Transactional
    void organizerCanEditUnpublishAndCancelOnlyOwnedEvents() throws Exception {
        Event existing = repo.findAll().get(0);
        String createRequest = """
                {
                  "title": "Événement à gérer",
                  "summary": "Résumé",
                  "description": "Description",
                  "startsAt": "2030-06-01T18:00:00Z",
                  "organizer": "Organisateur",
                  "venueId": %d,
                  "categoryId": %d,
                  "ticketTiers": [
                    {"name": "STANDARD", "price": 25.00, "capacity": 100}
                  ]
                }
                """.formatted(existing.getVenue().getId(), existing.getCategory().getId());
        mockMvc.perform(post("/api/v1/events")
                        .with(jwt().jwt(token -> token.subject("event-owner"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createRequest))
                .andExpect(status().isCreated());
        Long eventId = repo.findAll().stream()
                .filter(event -> event.getTitle().equals("Événement à gérer"))
                .map(Event::getId)
                .findFirst()
                .orElseThrow();

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                                "/api/v1/events/{id}", eventId)
                        .with(jwt().jwt(token -> token.subject("event-owner"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Événement modifié",
                                  "summary": "Nouveau résumé",
                                  "description": "Description",
                                  "startsAt": "2030-06-02T18:00:00Z",
                                  "endsAt": null,
                                  "organizer": "Organisateur"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Événement modifié"));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                                "/api/v1/events/{id}", eventId)
                        .with(jwt().jwt(token -> token.subject("another-owner"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "Tentative non autorisée",
                                  "summary": "Résumé",
                                  "description": "",
                                  "startsAt": "2030-06-02T18:00:00Z",
                                  "endsAt": null,
                                  "organizer": "Organisateur"
                                }
                                """))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/events/{id}/unpublish", eventId)
                        .with(jwt().jwt(token -> token.subject("event-owner"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"));

        when(bookingClient.cancelForEvent(eq(eventId), anyString())).thenReturn(2);
        mockMvc.perform(post("/api/v1/events/{id}/cancel", eventId)
                        .with(jwt().jwt(token -> token.subject("event-owner"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        verify(bookingClient).cancelForEvent(eq(eventId), org.mockito.ArgumentMatchers.argThat(value -> value.startsWith("Bearer ")));
    }

    @Test
    void reservesAndReleasesCapacity() throws Exception {
        Long id = repo.findAll().stream()
                .filter(e -> e.getStatus() == EventStatus.PUBLISHED)
                .map(Event::getId).findFirst().orElseThrow();

        // 1. Reserve 2 seats
        mockMvc.perform(post("/api/v1/events/{id}/reserve-capacity", id)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .param("quantity", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(2))
                .andExpect(jsonPath("$.unitPrice").exists());

        // 2. Reject excessive capacity (409 Conflict)
        mockMvc.perform(post("/api/v1/events/{id}/reserve-capacity", id)
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT")))
                        .param("quantity", "999999"))
                .andExpect(status().isConflict());
    }
}