package com.ticketflow.ticket.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ticketflow.ticket.dto.TicketValidationResponse;
import com.ticketflow.ticket.dto.TicketValidationResult;
import com.ticketflow.ticket.service.TicketIssuer;
import com.ticketflow.ticket.repository.TicketRepository;
import com.ticketflow.ticket.service.TicketValidator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import com.ticketflow.ticket.config.SecurityConfig;

@WebMvcTest(TicketController.class)
@Import(SecurityConfig.class)
class TicketControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    TicketRepository ticketRepository;

    @MockBean
    TicketValidator ticketValidator;

    @MockBean
    TicketIssuer ticketIssuer;

    @Test
    void allowsOrganizersToValidateTickets() throws Exception {
        when(ticketValidator.validate("TKT-123"))
                .thenReturn(new TicketValidationResponse("TKT-123", TicketValidationResult.VALIDATED, "Ticket accepted."));

        mockMvc.perform(post("/api/v1/tickets/TKT-123/validate")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ORGANIZER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("VALIDATED"));

        verify(ticketValidator).validate("TKT-123");
    }

    @Test
    void allowsAdminsToValidateTickets() throws Exception {
        when(ticketValidator.validate("TKT-123"))
                .thenReturn(new TicketValidationResponse("TKT-123", TicketValidationResult.VALIDATED, "Billet accepté."));

        mockMvc.perform(post("/api/v1/tickets/TKT-123/validate")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("VALIDATED"));

        verify(ticketValidator).validate("TKT-123");
    }

    @Test
    void rejectsClientsFromTicketValidation() throws Exception {
        mockMvc.perform(post("/api/v1/tickets/TKT-123/validate")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isForbidden());

        verifyNoInteractions(ticketValidator);
    }

    @Test
    void allowsClientsToReconcileTheirIndividualTickets() throws Exception {
        when(ticketIssuer.reconcileMyTickets("user")).thenReturn(java.util.List.of());

        mockMvc.perform(post("/api/v1/tickets/me/reconcile")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        verify(ticketIssuer).reconcileMyTickets("user");
    }
}
