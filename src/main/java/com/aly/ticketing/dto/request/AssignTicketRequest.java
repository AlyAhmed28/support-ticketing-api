package com.aly.ticketing.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Payload for {@code PATCH /api/v1/tickets/{id}/assignee} (TASK-005).
 *
 * <p>Only an administrator may name an arbitrary agent. An agent calling this endpoint may
 * pass their own id to pick up an unassigned ticket; the rule is enforced in
 * {@code TicketAccessPolicy}.
 */
public record AssignTicketRequest(

        @NotNull(message = "Agent id is required")
        @Positive(message = "Agent id must be a positive number")
        Long agentId
) {
}
