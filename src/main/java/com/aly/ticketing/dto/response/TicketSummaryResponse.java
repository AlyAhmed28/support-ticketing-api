package com.aly.ticketing.dto.response;

import com.aly.ticketing.domain.entity.Ticket;
import com.aly.ticketing.domain.enums.TicketCategory;
import com.aly.ticketing.domain.enums.TicketPriority;
import com.aly.ticketing.domain.enums.TicketStatus;

import java.time.Instant;

/**
 * The lightweight projection used in list endpoints.
 *
 * <p>It omits the description, comments and history. A queue view showing fifty tickets does
 * not need fifty full descriptions, and sending them would make the payload an order of
 * magnitude larger for no benefit.
 */
public record TicketSummaryResponse(
        Long id,
        String title,
        TicketCategory category,
        TicketPriority priority,
        TicketStatus status,
        UserSummaryResponse createdBy,
        UserSummaryResponse assignedTo,
        Instant createdAt,
        Instant updatedAt
) {

    public static TicketSummaryResponse from(Ticket ticket) {
        return new TicketSummaryResponse(
                ticket.getId(),
                ticket.getTitle(),
                ticket.getCategory(),
                ticket.getPriority(),
                ticket.getStatus(),
                UserSummaryResponse.from(ticket.getCreatedBy()),
                UserSummaryResponse.from(ticket.getAssignedTo()),
                ticket.getCreatedAt(),
                ticket.getUpdatedAt()
        );
    }
}
