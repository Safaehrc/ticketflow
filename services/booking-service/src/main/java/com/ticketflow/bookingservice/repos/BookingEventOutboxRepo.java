package com.ticketflow.bookingservice.repos;

import com.ticketflow.bookingservice.entities.BookingEventOutbox;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingEventOutboxRepo extends JpaRepository<BookingEventOutbox, String> {

    List<BookingEventOutbox> findTop50ByPublishedAtIsNullAndNextAttemptAtBeforeOrderByCreatedAtAsc(
            Instant now);
}
