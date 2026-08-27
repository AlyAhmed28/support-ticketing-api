package com.aly.ticketing.dto.response;

import com.aly.ticketing.domain.entity.TicketStatusHistory;
import com.aly.ticketing.domain.enums.TicketStatus;

import java.time.Instant;

/** One entry from a ticket's audit trail (TASK-012). */
public record StatusHistoryResponse(
        Long id,
        TicketStatus oldStatus,
        TicketStatus newStatus,
        UserSummaryResponse changedBy,
        String note,
        Instant changedAt
) {

    public static StatusHistoryResponse from(TicketStatusHistory history) {
        return new StatusHistoryResponse(
                history.getId(),
                history.getOldStatus(),
                history.getNewStatus(),
                UserSummaryResponse.from(history.getChangedBy()),
                history.getNote(),
                history.getChangedAt()
        );
    }
}
