package com.ticketflow.ticket.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ticketflow.ticket.model.Ticket;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class TicketRepositoryTest {

    @Autowired
    TicketRepository ticketRepository;

    @Test
    void onlyOneConcurrentValidationCanChangeAValidTicketToUsed() {
        Ticket ticket = new Ticket();
        ticket.setBookingReference("BK-123");
        ticket.setTicketCode("TKT-123");
        ticket.setTicketNumber(1);
        ticket.setTicketCount(1);
        ticket.setStatus("VALID");
        ticket = ticketRepository.saveAndFlush(ticket);

        assertEquals(1, ticketRepository.markUsedIfValid(ticket.getId()));
        assertEquals(0, ticketRepository.markUsedIfValid(ticket.getId()));
        assertEquals("USED", ticketRepository.findById(ticket.getId()).orElseThrow().getStatus());
    }

    @Test
    void cancelledBookingsCanInvalidateOnlyTicketsThatRemainValid() {
        Ticket ticket = new Ticket();
        ticket.setBookingReference("BK-456");
        ticket.setTicketCode("TKT-456");
        ticket.setTicketNumber(1);
        ticket.setTicketCount(1);
        ticket.setStatus("VALID");
        ticket = ticketRepository.saveAndFlush(ticket);

        assertEquals(1, ticketRepository.markCancelledIfValid(ticket.getId()));
        assertEquals(0, ticketRepository.markUsedIfValid(ticket.getId()));
        assertEquals("CANCELLED", ticketRepository.findById(ticket.getId()).orElseThrow().getStatus());
    }

    @Test
    void storesSeveralIndividuallyNumberedTicketsForOneBooking() {
        Ticket first = ticket("BK-MULTI", "TKT-ONE", 1, 2);
        Ticket second = ticket("BK-MULTI", "TKT-TWO", 2, 2);

        ticketRepository.saveAllAndFlush(java.util.List.of(first, second));

        assertEquals(2, ticketRepository.findAllByBookingReferenceOrderByTicketNumber("BK-MULTI").size());
        assertEquals(2, ticketRepository.cancelAllValidByBookingReference("BK-MULTI"));
        assertEquals(2, ticketRepository.findAllByBookingReferenceOrderByTicketNumber("BK-MULTI")
                .stream().filter(ticket -> "CANCELLED".equals(ticket.getStatus())).count());
    }

    private Ticket ticket(String reference, String code, int number, int count) {
        Ticket ticket = new Ticket();
        ticket.setBookingReference(reference);
        ticket.setTicketCode(code);
        ticket.setTicketNumber(number);
        ticket.setTicketCount(count);
        ticket.setStatus("VALID");
        return ticket;
    }
}
