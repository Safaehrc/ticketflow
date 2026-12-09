package com.ticketflow.eventservice.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record EventRequest(
        @NotBlank String title,
        @NotBlank @Size(max = 500) String summary,
        @Size(max = 4000) String description,
        @NotNull Instant startsAt,
        Instant endsAt,
        @NotBlank String organizer,
        @NotNull Long venueId,
        @NotNull Long categoryId,
        @NotEmpty List<@Valid TicketTierRequest> ticketTiers) {

    public record TicketTierRequest(
            @NotBlank String name,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 8, fraction = 2) BigDecimal price,
            @Positive int capacity) {
    }
}
