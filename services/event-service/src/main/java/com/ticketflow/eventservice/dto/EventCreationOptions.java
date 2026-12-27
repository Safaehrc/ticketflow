package com.ticketflow.eventservice.dto;

import java.util.List;

public record EventCreationOptions(List<CategoryOption> categories, List<VenueOption> venues) {

    public record CategoryOption(Long id, String name) { }

    public record VenueOption(Long id, String name, String city, String address, int capacity) { }
}
