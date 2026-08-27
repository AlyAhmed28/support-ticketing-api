package com.aly.ticketing.dto.request;

import com.aly.ticketing.domain.enums.TicketStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Payload for {@code PATCH /api/v1/tickets/{id}/status} (TASK-006). */
public record UpdateStatusRequest(

        @NotNull(message = "Status is required")
        TicketStatus status,

        /** Optional explanation, stored verbatim on the status-history row (TASK-012). */
        @Size(max = 500, message = "Note must not exceed 500 characters")
        String note
) {
}
