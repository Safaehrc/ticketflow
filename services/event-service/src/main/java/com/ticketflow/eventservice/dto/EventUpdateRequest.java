package com.ticketflow.eventservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record EventUpdateRequest(
        @NotBlank String title,
        @NotBlank @Size(max = 500) String summary,
        @Size(max = 4000) String description,
        @NotNull Instant startsAt,
        Instant endsAt,
        @NotBlank String organizer) {
}
