package com.aly.ticketing.dto.request;

import com.aly.ticketing.domain.enums.TicketCategory;
import com.aly.ticketing.domain.enums.TicketPriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Payload for {@code POST /api/v1/tickets} (TASK-002, TASK-005).
 *
 * <p>Note what is <em>absent</em>: there is no {@code status}, no {@code createdBy} and no
 * {@code assignedTo}. A new ticket is always {@code OPEN}, always owned by the authenticated
 * caller, and always unassigned. Accepting those from the client would let a customer create
 * a ticket that is already {@code CLOSED}, or attribute one to somebody else.
 */
public record CreateTicketRequest(

        @NotBlank(message = "Title is required")
        @Size(min = 5, max = 150, message = "Title must be between 5 and 150 characters")
        String title,

        @NotBlank(message = "Description is required")
        @Size(min = 10, max = 5000, message = "Description must be between 10 and 5000 characters")
        String description,

        /**
         * {@code @NotNull} rather than {@code @NotBlank}: this is an enum, not a String.
         * If the client sends a value outside the enum, Jackson fails to deserialize it and
         * the request is rejected with 400 before validation even runs.
         */
        @NotNull(message = "Category is required")
        TicketCategory category,

        @NotNull(message = "Priority is required")
        TicketPriority priority
) {
}
