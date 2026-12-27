package com.ticketflow.payment.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ticketflow.payment.config.SecurityConfig;
import com.ticketflow.payment.dto.PaymentSimulationResponse;
import com.ticketflow.payment.service.PaymentSimulator;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PaymentController.class)
@Import(SecurityConfig.class)
class PaymentControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockBean
    PaymentSimulator paymentSimulator;

    @Test
    void allowsClientsToStartADemoPayment() throws Exception {
        when(paymentSimulator.simulatePayment("BK-123"))
                .thenReturn(new PaymentSimulationResponse(
                        "demo-1", "BK-123", new BigDecimal("125.00"), "MAD", "SIMULATED", "DEMO"));

        mockMvc.perform(post("/api/v1/payments/BK-123/simulate")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SIMULATED"))
                .andExpect(jsonPath("$.mode").value("DEMO"))
                .andExpect(jsonPath("$.amount").value(125.0))
                .andExpect(jsonPath("$.currency").value("MAD"));

        verify(paymentSimulator).simulatePayment("BK-123");
    }

    @Test
    void rejectsAdminsAndDoesNotRunTheDemoPayment() throws Exception {
        mockMvc.perform(post("/api/v1/payments/BK-123/simulate")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isForbidden());

        verifyNoInteractions(paymentSimulator);
    }
}
