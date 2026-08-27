package com.aly.ticketing.service;

import com.aly.ticketing.domain.entity.Ticket;
import com.aly.ticketing.domain.entity.User;
import com.aly.ticketing.domain.enums.Role;
import com.aly.ticketing.exception.ForbiddenOperationException;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * Every authorization rule that depends on the ticket itself, in one place (TASK-009).
 *
 * <p><strong>Why a separate class.</strong> These checks are needed by several service methods
 * and are the rules most likely to be audited or changed. Scattering them through
 * {@code TicketService} would mean the answer to "who is allowed to close a ticket?" is spread
 * across five methods, and adding a sixth method is an opportunity to forget the check
 * entirely. Gathered here they can be read as a specification and unit-tested in isolation.
 *
 * <p><strong>The rules.</strong>
 * <table border="1">
 *   <caption>Permissions by role</caption>
 *   <tr><th>Action</th><th>CUSTOMER</th><th>AGENT</th><th>ADMIN</th></tr>
 *   <tr><td>Create a ticket</td><td>yes</td><td>no</td><td>yes</td></tr>
 *   <tr><td>View a ticket</td><td>own only</td><td>assigned or unassigned</td><td>any</td></tr>
 *   <tr><td>Comment</td><td>own only</td><td>assigned only</td><td>any</td></tr>
 *   <tr><td>Change status</td><td>no</td><td>assigned, or unassigned (claims it)</td><td>any</td></tr>
 *   <tr><td>Change priority</td><td>no</td><td>assigned only</td><td>any</td></tr>
 *   <tr><td>Assign a ticket</td><td>no</td><td>self, if unassigned</td><td>any agent</td></tr>
 * </table>
 *
 * <p>Methods are named {@code ensure...} rather than {@code check...} because they are void and
 * throw on failure. A boolean-returning {@code check} invites the caller to ignore the result;
 * a void {@code ensure} cannot be ignored.
 */
@Component
public class TicketAccessPolicy {

    /**
     * A caller may read a ticket when they raised it, when it is assigned to them, when they
     * are an agent and it is still unassigned (so the queue is visible to those who work it),
     * or when they are an administrator.
     */
    public void ensureCanView(User caller, Ticket ticket) {
        if (isAdmin(caller) || isCreator(caller, ticket) || isAssignee(caller, ticket)) {
            return;
        }
        if (caller.getRole() == Role.AGENT && !ticket.isAssigned()) {
            return;
        }
        // The message deliberately does not distinguish "does not exist" from "not yours".
        // Revealing which one is true lets a caller enumerate ticket ids that are not theirs.
        throw new ForbiddenOperationException("You do not have access to this ticket");
    }

    /** Commenting is limited to the people actually involved in the conversation (TASK-008). */
    public void ensureCanComment(User caller, Ticket ticket) {
        if (isAdmin(caller) || isCreator(caller, ticket) || isAssignee(caller, ticket)) {
            return;
        }
        throw new ForbiddenOperationException(
                "Only the ticket owner, the assigned agent, or an administrator may comment on this ticket");
    }

    /**
     * Status changes belong to whoever is doing the work (TASK-006).
     *
     * <p>A customer cannot close their own ticket. That is a considered decision, not an
     * oversight: closure is the event support metrics are built on, so it stays with the
     * agent who can confirm the resolution.
     */
    public void ensureCanChangeStatus(User caller, Ticket ticket) {
        if (isAdmin(caller)) {
            return;
        }
        if (caller.getRole() == Role.AGENT) {
            // Their own ticket, or one nobody has claimed yet — moving an unassigned ticket to
            // IN_PROGRESS is precisely how an agent picks work up, and TicketService assigns it
            // to them as part of that transition.
            if (isAssignee(caller, ticket) || !ticket.isAssigned()) {
                return;
            }
            throw new ForbiddenOperationException(
                    "You can only change the status of tickets assigned to you");
        }
        throw new ForbiddenOperationException("Only support agents and administrators may change ticket status");
    }

    /** Re-prioritising is a triage decision, so it follows the same rule as status (TASK-007). */
    public void ensureCanChangePriority(User caller, Ticket ticket) {
        if (isAdmin(caller)) {
            return;
        }
        if (caller.getRole() == Role.AGENT && isAssignee(caller, ticket)) {
            return;
        }
        if (caller.getRole() == Role.AGENT) {
            throw new ForbiddenOperationException(
                    "You can only change the priority of tickets assigned to you");
        }
        throw new ForbiddenOperationException("Only support agents and administrators may change ticket priority");
    }

    /**
     * Assignment rules (TASK-005).
     *
     * <p>An administrator may route any ticket to any agent. An agent may only pull an
     * unassigned ticket to themselves — they can neither take work away from a colleague nor
     * push their own work onto one.
     */
    public void ensureCanAssign(User caller, Ticket ticket, Long targetAgentId) {
        if (isAdmin(caller)) {
            return;
        }
        if (caller.getRole() != Role.AGENT) {
            throw new ForbiddenOperationException("Only support agents and administrators may assign tickets");
        }
        if (!Objects.equals(caller.getId(), targetAgentId)) {
            throw new ForbiddenOperationException(
                    "As an agent you may only assign a ticket to yourself");
        }
        if (ticket.isAssigned() && !isAssignee(caller, ticket)) {
            throw new ForbiddenOperationException(
                    "This ticket is already assigned to another agent; ask an administrator to reassign it");
        }
    }

    // ------------------------------------------------------------------
    // Small private predicates. Extracted so the rules above read as prose.
    // ------------------------------------------------------------------

    private boolean isAdmin(User caller) {
        return caller.getRole() == Role.ADMIN;
    }

    private boolean isCreator(User caller, Ticket ticket) {
        return Objects.equals(ticket.getCreatedBy().getId(), caller.getId());
    }

    private boolean isAssignee(User caller, Ticket ticket) {
        return ticket.isAssigned() && Objects.equals(ticket.getAssignedTo().getId(), caller.getId());
    }
}
