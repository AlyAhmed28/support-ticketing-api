package com.aly.ticketing.dto.response;

import com.aly.ticketing.domain.enums.TicketCategory;
import com.aly.ticketing.domain.enums.TicketPriority;
import com.aly.ticketing.domain.enums.TicketStatus;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * The full representation of a single ticket.
 *
 * <p>{@code allowedTransitions} is derived, not stored: it is
 * {@code status.allowedTransitions()}. Publishing it means a client can disable the buttons
 * that would be rejected, instead of discovering the rule by trial and error. The server
 * still enforces the rule regardless of what the client does with this field.
 */
public record TicketResponse(
        Long id,
        String title,
        String description,
        TicketCategory category,
        TicketPriority priority,
        TicketStatus status,
        Set<TicketStatus> allowedTransitions,
        UserSummaryResponse createdBy,
        UserSummaryResponse assignedTo,
        List<CommentResponse> comments,
        List<StatusHistoryResponse> statusHistory,
        Instant createdAt,
        Instant updatedAt
) {
}
