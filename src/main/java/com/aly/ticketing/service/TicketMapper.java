package com.aly.ticketing.service;

import com.aly.ticketing.domain.entity.Comment;
import com.aly.ticketing.domain.entity.Ticket;
import com.aly.ticketing.domain.entity.TicketStatusHistory;
import com.aly.ticketing.dto.response.CommentResponse;
import com.aly.ticketing.dto.response.StatusHistoryResponse;
import com.aly.ticketing.dto.response.TicketResponse;
import com.aly.ticketing.dto.response.UserSummaryResponse;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Converts {@link Ticket} entities into their API representation.
 *
 * <p>Written by hand rather than generated with MapStruct or ModelMapper. For a mapping this
 * small, a reflective mapper adds a dependency and a layer of magic in exchange for saving a
 * dozen lines, and silently produces wrong output when a field is renamed. Explicit code fails
 * to compile instead.
 */
@Component
public class TicketMapper {

    /**
     * Full representation, including the conversation and the audit trail.
     *
     * <p>The collections are passed in rather than read from {@code ticket.getComments()}
     * because they are lazily loaded: touching them here would trigger extra queries at an
     * unpredictable point, or a {@code LazyInitializationException} if the transaction has
     * already closed. The caller loads them deliberately, through their own repositories.
     */
    public TicketResponse toResponse(Ticket ticket,
                                     List<Comment> comments,
                                     List<TicketStatusHistory> history) {
        return new TicketResponse(
                ticket.getId(),
                ticket.getTitle(),
                ticket.getDescription(),
                ticket.getCategory(),
                ticket.getPriority(),
                ticket.getStatus(),
                ticket.getStatus().allowedTransitions(),
                UserSummaryResponse.from(ticket.getCreatedBy()),
                UserSummaryResponse.from(ticket.getAssignedTo()),
                comments.stream().map(CommentResponse::from).toList(),
                history.stream().map(StatusHistoryResponse::from).toList(),
                ticket.getCreatedAt(),
                ticket.getUpdatedAt());
    }
}
