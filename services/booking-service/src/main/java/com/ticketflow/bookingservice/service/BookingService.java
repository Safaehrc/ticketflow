package com.ticketflow.bookingservice.service;

import com.ticketflow.bookingservice.clients.CapacityReservationResponse;
import com.ticketflow.bookingservice.clients.EventClient;
import com.ticketflow.bookingservice.clients.EventResponse;
import com.ticketflow.bookingservice.dto.BookingRequest;
import com.ticketflow.bookingservice.dto.PageResponse;
import com.ticketflow.bookingservice.entities.Booking;
import com.ticketflow.bookingservice.events.BookingEventPublisher;
import com.ticketflow.bookingservice.exceptions.BookingExpiredException;
import com.ticketflow.bookingservice.exceptions.BookingNotFoundException;
import com.ticketflow.bookingservice.exceptions.CapacityExceededException;
import com.ticketflow.bookingservice.exceptions.EventNotFoundException;
import com.ticketflow.bookingservice.exceptions.EventServiceUnavailableException;
import com.ticketflow.bookingservice.repos.BookingRepo;
import feign.FeignException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import com.ticketflow.bookingservice.entities.BookingStatus;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.client.circuitbreaker.NoFallbackAvailableException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookingService {

    private static final Logger log = LoggerFactory.getLogger(BookingService.class);
    private static final Duration HOLD_DURATION = Duration.ofMinutes(15);

    private final EventClient eventClient;
    private final BookingRepo repo;
    private final BookingEventPublisher eventPublisher;

    public BookingService(EventClient eventClient, BookingRepo repo, BookingEventPublisher eventPublisher) {
        this.eventClient = eventClient;
        this.repo = repo;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public Booking create(BookingRequest request, Long customerId, String customerSubject) {
        // Idempotence : si une clé est fournie et qu'une réservation existe déjà, on la renvoie
        if (request.idempotencyKey() != null && !request.idempotencyKey().isBlank()) {
            var existing = repo.findByIdempotencyKeyAndCustomerSubject(
                    request.idempotencyKey(), customerSubject);
            if (existing.isPresent()) {
                return existing.get();
            }
        }

        // 1. Validation de l'événement et disponibilité via appel distant (protégé par Circuit Breaker)
        EventResponse event = fetchEvent(request.eventId());

        // 2. Réservation atomique de la capacité dans event-service
        BigDecimal unitPrice = BigDecimal.valueOf(50.00);
        String tierName = "STANDARD";
        Long tierId = request.ticketTierId();

        try {
            CapacityReservationResponse cap = eventClient.reserveCapacity(request.eventId(), request.ticketTierId(), request.quantity());
            if (cap != null) {
                if (cap.unitPrice() != null) unitPrice = cap.unitPrice();
                if (cap.tierName() != null) tierName = cap.tierName();
                if (cap.ticketTierId() != null) tierId = cap.ticketTierId();
            }
        } catch (FeignException.Conflict ex) {
            throw new CapacityExceededException("Capacity exceeded for event: " + request.eventId());
        } catch (FeignException | CallNotPermittedException | NoFallbackAvailableException ex) {
            Throwable cause = (ex instanceof NoFallbackAvailableException && ex.getCause() != null)
                    ? ex.getCause() : ex;
            throw new EventServiceUnavailableException(cause);
        }

        BigDecimal totalPrice = unitPrice.multiply(BigDecimal.valueOf(request.quantity()));
        String bookingReference = "BK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Instant now = Instant.now();
        Booking booking = new Booking(
                bookingReference,
                customerId,
                customerSubject,
                event.id(),
                event.title(),
                tierId,
                tierName,
                unitPrice,
                totalPrice,
                request.quantity(),
                BookingStatus.PENDING_PAYMENT,
                request.idempotencyKey(),
                now,
                now.plus(HOLD_DURATION)
        );

        Booking savedBooking = repo.save(booking);
        eventPublisher.publishCreated(savedBooking);
        return savedBooking;
    }

    @Transactional
    public Booking getById(Long id, String customerSubject, boolean privileged) {
        Booking booking = findByIdForAccess(id, customerSubject, privileged);
        checkAndHandleExpiration(booking);
        return booking;
    }

    @Transactional
    public Booking getByIdForOrganizer(Long id, String authorization) {
        Booking booking = repo.findById(id).orElseThrow(() -> new BookingNotFoundException(id));
        if (!eventClient.isOwnedByCurrentOrganizer(booking.getEventId(), authorization)) {
            throw new BookingNotFoundException(id);
        }
        checkAndHandleExpiration(booking);
        return booking;
    }

    @Transactional
    public Booking getByReference(String reference, String customerSubject, boolean privileged) {
        Booking booking = (privileged
                ? repo.findByBookingReference(reference)
                : repo.findByBookingReferenceAndCustomerSubject(reference, customerSubject))
                .orElseThrow(() -> new BookingNotFoundException(reference));
        checkAndHandleExpiration(booking);
        return booking;
    }

    @Transactional
    public Booking getByReferenceForOrganizer(String reference, String authorization) {
        Booking booking = repo.findByBookingReference(reference)
                .orElseThrow(() -> new BookingNotFoundException(reference));
        if (!eventClient.isOwnedByCurrentOrganizer(booking.getEventId(), authorization)) {
            throw new BookingNotFoundException(reference);
        }
        checkAndHandleExpiration(booking);
        return booking;
    }

    @Transactional
    public List<Booking> getByCustomerSubject(String customerSubject) {
        List<Booking> bookings = repo.findByCustomerSubject(customerSubject);
        bookings.forEach(this::checkAndHandleExpiration);
        return bookings;
    }

    @Transactional
    public List<Booking> getAllBookings() {
        List<Booking> bookings = repo.findAllByOrderByCreatedAtDesc();
        bookings.forEach(this::checkAndHandleExpiration);
        return bookings;
    }

    @Transactional
    public PageResponse<Booking> searchAdminBookings(String query, BookingStatus status, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 50);
        String normalizedQuery = query == null || query.isBlank() ? null : query.trim();
        Page<Booking> result = repo.searchAdminBookings(
                normalizedQuery,
                status,
                PageRequest.of(safePage, safeSize));
        result.getContent().forEach(this::checkAndHandleExpiration);
        return new PageResponse<>(result.getContent(), result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    @Transactional
    public int cancelAllForEvent(Long eventId) {
        int cancelled = 0;
        for (Booking booking : repo.findAllByEventId(eventId)) {
            if (booking.getStatus() != BookingStatus.PENDING_PAYMENT
                    && booking.getStatus() != BookingStatus.CONFIRMED) {
                continue;
            }
            booking.cancel();
            safeReleaseCapacity(booking);
            Booking savedBooking = repo.save(booking);
            if (savedBooking.getStatus() == BookingStatus.REFUND_PENDING) {
                savedBooking.markRefunded();
                savedBooking = repo.save(savedBooking);
                eventPublisher.publishRefunded(savedBooking);
            } else {
                eventPublisher.publishCancelled(savedBooking);
            }
            cancelled++;
        }
        return cancelled;
    }

    @Transactional
    public Booking confirm(Long id, String customerSubject, boolean privileged) {
        Booking booking = findByIdForAccess(id, customerSubject, privileged);
        if (booking.getStatus() == BookingStatus.PENDING_PAYMENT && Instant.now().isAfter(booking.getExpiresAt())) {
            booking.expire();
            safeReleaseCapacity(booking);
            repo.save(booking);
            throw new BookingExpiredException(id);
        }
        booking.confirm();
        Booking savedBooking = repo.save(booking);
        eventPublisher.publishConfirmed(savedBooking);
        return savedBooking;
    }

    @Transactional
    public Booking cancel(Long id, String customerSubject, boolean privileged) {
        Booking booking = findByIdForAccess(id, customerSubject, privileged);
        booking.cancel();
        safeReleaseCapacity(booking);
        Booking savedBooking = repo.save(booking);
        if (savedBooking.getStatus() == BookingStatus.REFUND_PENDING) {
            savedBooking.markRefunded();
            savedBooking = repo.save(savedBooking);
            eventPublisher.publishRefunded(savedBooking);
        } else {
            eventPublisher.publishCancelled(savedBooking);
        }
        return savedBooking;
    }

    @Scheduled(fixedRate = 30000)
    @Transactional
    public int expirePendingBookings() {
        Instant now = Instant.now();
        List<Booking> expired = repo.findByStatusAndExpiresAtBefore(BookingStatus.PENDING_PAYMENT, now);
        for (Booking b : expired) {
            log.info("Expiring pending booking reference {} (ID {})", b.getBookingReference(), b.getId());
            b.expire();
            safeReleaseCapacity(b);
            repo.save(b);
            eventPublisher.publishExpired(b);
        }
        return expired.size();
    }

    private void checkAndHandleExpiration(Booking booking) {
        if (booking.getStatus() == BookingStatus.PENDING_PAYMENT && Instant.now().isAfter(booking.getExpiresAt())) {
            booking.expire();
            safeReleaseCapacity(booking);
            repo.save(booking);
            eventPublisher.publishExpired(booking);
        }
    }

    private void safeReleaseCapacity(Booking b) {
        try {
            if (b.getTicketTierId() != null) {
                eventClient.releaseCapacity(b.getEventId(), b.getTicketTierId(), b.getQuantity());
            }
        } catch (Exception ex) {
            log.warn("Failed to release capacity for booking {}: {}", b.getId(), ex.getMessage());
        }
    }

    private Booking findByIdForAccess(Long id, String customerSubject, boolean privileged) {
        return (privileged
                ? repo.findById(id)
                : repo.findByIdAndCustomerSubject(id, customerSubject))
                .orElseThrow(() -> new BookingNotFoundException(id));
    }

    private EventResponse fetchEvent(Long eventId) {
        try {
            return eventClient.getById(eventId);
        } catch (FeignException | CallNotPermittedException | NoFallbackAvailableException ex) {
            Throwable cause = (ex instanceof NoFallbackAvailableException && ex.getCause() != null)
                    ? ex.getCause() : ex;
            if (cause instanceof FeignException.NotFound) {
                throw new EventNotFoundException(eventId);
            }
            throw new EventServiceUnavailableException(cause);
        }
    }
}
