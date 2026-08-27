package com.aly.ticketing.dto.request;

import com.aly.ticketing.domain.enums.TicketPriority;
import jakarta.validation.constraints.NotNull;

/** Payload for {@code PATCH /api/v1/tickets/{id}/priority} (TASK-007). */
public record UpdatePriorityRequest(

        @NotNull(message = "Priority is required")
        TicketPriority priority
) {
}
