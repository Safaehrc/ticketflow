package com.ticketflow.bookingservice.repos;

import com.ticketflow.bookingservice.entities.Booking;
import com.ticketflow.bookingservice.entities.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface BookingRepo extends JpaRepository<Booking, Long> {
    List<Booking> findByCustomerSubject(String customerSubject);
    Optional<Booking> findByIdAndCustomerSubject(Long id, String customerSubject);
    Optional<Booking> findByBookingReference(String bookingReference);
    Optional<Booking> findByBookingReferenceAndCustomerSubject(String bookingReference, String customerSubject);
    Optional<Booking> findByIdempotencyKeyAndCustomerSubject(String idempotencyKey, String customerSubject);
    List<Booking> findByStatusAndExpiresAtBefore(BookingStatus status, Instant now);
}
