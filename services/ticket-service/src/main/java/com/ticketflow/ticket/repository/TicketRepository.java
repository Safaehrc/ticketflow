package com.ticketflow.ticket.repository;

import com.ticketflow.ticket.model.Ticket;
import com.ticketflow.ticket.dto.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;

public interface TicketRepository extends JpaRepository<Ticket, String> {
    List<Ticket> findAllByBookingReferenceOrderByTicketNumber(String bookingReference);
    Optional<Ticket> findFirstByBookingReferenceOrderByTicketNumber(String bookingReference);
    Optional<Ticket> findFirstByBookingReferenceAndOwnerSubjectOrderByTicketNumber(
            String bookingReference, String ownerSubject);
    Optional<Ticket> findByTicketCode(String ticketCode);
    List<Ticket> findAllByOwnerSubjectOrderByIssuedAtDescTicketNumberAsc(String ownerSubject);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("update Ticket t set t.status = 'CANCELLED' where t.bookingReference = :reference and t.status = 'VALID'")
    int cancelAllValidByBookingReference(@Param("reference") String reference);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("update Ticket t set t.status = 'USED' where t.id = :id and t.status = 'VALID'")
    int markUsedIfValid(@Param("id") String id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("update Ticket t set t.status = 'CANCELLED' where t.id = :id and t.status = 'VALID'")
    int markCancelledIfValid(@Param("id") String id);

    @Query(value = """
            select * from tickets t
            where (cast(:status as varchar) is null or t.status = cast(:status as varchar))
              and (cast(:query as varchar) is null
                   or lower(t.ticket_code) like '%' || lower(cast(:query as varchar)) || '%'
                   or lower(t.booking_reference) like '%' || lower(cast(:query as varchar)) || '%')
            order by t.issued_at desc, t.id desc
            """,
            countQuery = """
            select count(*) from tickets t
            where (cast(:status as varchar) is null or t.status = cast(:status as varchar))
              and (cast(:query as varchar) is null
                   or lower(t.ticket_code) like '%' || lower(cast(:query as varchar)) || '%'
                   or lower(t.booking_reference) like '%' || lower(cast(:query as varchar)) || '%')
            """,
            nativeQuery = true)
    Page<Ticket> search(@Param("query") String query, @Param("status") String status, Pageable pageable);
}