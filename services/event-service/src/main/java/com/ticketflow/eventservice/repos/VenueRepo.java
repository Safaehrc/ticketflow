package com.ticketflow.eventservice.repos;

import com.ticketflow.eventservice.entities.Venue;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VenueRepo extends JpaRepository<Venue, Long> {
    java.util.Optional<Venue> findByNameIgnoreCaseAndCityIgnoreCase(String name, String city);
}