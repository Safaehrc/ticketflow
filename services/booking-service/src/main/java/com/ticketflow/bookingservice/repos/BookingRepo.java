package com.ticketflow.bookingservice.repos;

import com.ticketflow.bookingservice.entities.Booking;
import com.ticketflow.bookingservice.entities.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface BookingRepo extends JpaRepository<Booking, Long> {
    List<Booking> findAllByOrderByCreatedAtDesc();
    List<Booking> findAllByEventId(Long eventId);
    List<Booking> findByCustomerSubject(String customerSubject);
    Optional<Booking> findByIdAndCustomerSubject(Long id, String customerSubject);
    Optional<Booking> findByBookingReference(String bookingReference);
    Optional<Booking> findByBookingReferenceAndCustomerSubject(String bookingReference, String customerSubject);
    Optional<Booking> findByIdempotencyKeyAndCustomerSubject(String idempotencyKey, String customerSubject);
    List<Booking> findByStatusAndExpiresAtBefore(BookingStatus status, Instant now);

    @Query(value = """
            select * from bookings b
            where (cast(:status as varchar) is null or b.status = cast(:status as varchar))
              and (cast(:query as varchar) is null
                   or lower(b.booking_reference) like '%' || lower(cast(:query as varchar)) || '%'
                   or lower(b.event_title) like '%' || lower(cast(:query as varchar)) || '%'
                   or lower(b.tier_name) like '%' || lower(cast(:query as varchar)) || '%')
            order by b.created_at desc, b.id desc
            """,
            countQuery = """
            select count(*) from bookings b
            where (cast(:status as varchar) is null or b.status = cast(:status as varchar))
              and (cast(:query as varchar) is null
                   or lower(b.booking_reference) like '%' || lower(cast(:query as varchar)) || '%'
                   or lower(b.event_title) like '%' || lower(cast(:query as varchar)) || '%'
                   or lower(b.tier_name) like '%' || lower(cast(:query as varchar)) || '%')
            """,
            nativeQuery = true)
    Page<Booking> searchAdminBookings(
            @Param("query") String query,
            @Param("status") BookingStatus status,
            Pageable pageable);
}
