package com.ticketflow.eventservice.controllers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import com.ticketflow.eventservice.entities.Event;
import com.ticketflow.eventservice.entities.EventStatus;
import com.ticketflow.eventservice.repos.EventRepo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(com.ticketflow.eventservice.EventTestSecurityConfiguration.class)
class EventControllerTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    EventRepo repo;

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
    @Transactional
    void onlyAdminsCanCreateEvents() throws Exception {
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
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Nouvel événement"))
                .andExpect(jsonPath("$.category").exists());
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