package com.aly.ticketing.exception;

import com.aly.ticketing.domain.enums.TicketStatus;

import java.util.Set;

/**
 * Thrown when a caller attempts a status change the workflow does not permit (TASK-011).
 *
 * <p>Mapped to HTTP <strong>409 Conflict</strong>, not 400. The request itself is
 * syntactically valid and well-formed — {@code CLOSED} is a real status — but it conflicts
 * with the current state of the resource. 409 is the status code that says exactly that.
 *
 * <p>The exception carries the allowed transitions so the error response can tell the caller
 * what they could legitimately do instead.
 */
public class InvalidStatusTransitionException extends RuntimeException {

    private final TicketStatus currentStatus;
    private final TicketStatus requestedStatus;
    private final Set<TicketStatus> allowedTransitions;

    public InvalidStatusTransitionException(TicketStatus currentStatus, TicketStatus requestedStatus) {
        super(buildMessage(currentStatus, requestedStatus));
        this.currentStatus = currentStatus;
        this.requestedStatus = requestedStatus;
        this.allowedTransitions = currentStatus.allowedTransitions();
    }

    private static String buildMessage(TicketStatus current, TicketStatus requested) {
        if (current == requested) {
            return "Ticket is already in status %s".formatted(current);
        }
        if (current.isTerminal()) {
            return "Ticket is %s, which is a terminal status; no further transitions are allowed"
                    .formatted(current);
        }
        return "Cannot transition ticket from %s to %s".formatted(current, requested);
    }

    public TicketStatus getCurrentStatus() {
        return currentStatus;
    }

    public TicketStatus getRequestedStatus() {
        return requestedStatus;
    }

    public Set<TicketStatus> getAllowedTransitions() {
        return allowedTransitions;
    }
}
