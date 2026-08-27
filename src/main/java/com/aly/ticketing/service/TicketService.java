package com.aly.ticketing.service;

import com.aly.ticketing.domain.entity.Comment;
import com.aly.ticketing.domain.entity.Ticket;
import com.aly.ticketing.domain.entity.TicketStatusHistory;
import com.aly.ticketing.domain.entity.User;
import com.aly.ticketing.domain.enums.Role;
import com.aly.ticketing.domain.enums.TicketCategory;
import com.aly.ticketing.domain.enums.TicketPriority;
import com.aly.ticketing.domain.enums.TicketStatus;
import com.aly.ticketing.dto.request.AssignTicketRequest;
import com.aly.ticketing.dto.request.CreateTicketRequest;
import com.aly.ticketing.dto.request.UpdatePriorityRequest;
import com.aly.ticketing.dto.request.UpdateStatusRequest;
import com.aly.ticketing.dto.response.PageResponse;
import com.aly.ticketing.dto.response.TicketResponse;
import com.aly.ticketing.dto.response.TicketSummaryResponse;
import com.aly.ticketing.exception.BusinessRuleViolationException;
import com.aly.ticketing.exception.InvalidStatusTransitionException;
import com.aly.ticketing.exception.ResourceNotFoundException;
import com.aly.ticketing.repository.CommentRepository;
import com.aly.ticketing.repository.TicketRepository;
import com.aly.ticketing.repository.TicketStatusHistoryRepository;
import com.aly.ticketing.repository.UserRepository;
import com.aly.ticketing.repository.spec.TicketSpecifications;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * The ticket workflow: creation, retrieval, assignment, and the status and priority changes
 * that make up the agent's day.
 *
 * <p>All business rules live in this layer. Controllers only translate HTTP to method calls
 * and back, and repositories only talk to the database. That boundary is what makes the rules
 * testable without a web server and reusable from a future scheduled job or message consumer.
 */
@Service
@RequiredArgsConstructor
public class TicketService {

    private static final Logger log = LoggerFactory.getLogger(TicketService.class);

    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final CommentRepository commentRepository;
    private final TicketStatusHistoryRepository statusHistoryRepository;
    private final TicketAccessPolicy accessPolicy;
    private final TicketMapper ticketMapper;

    // =====================================================================
    // US-001 — a customer raises a ticket
    // =====================================================================

    /**
     * Creates a ticket owned by the caller (TASK-002).
     *
     * <p>Status, owner and assignee are set by the server, never taken from the request. A new
     * ticket is always {@link TicketStatus#OPEN} and always unassigned.
     */
    @Transactional
    public TicketResponse createTicket(CreateTicketRequest request, Long callerId) {

        User creator = loadUser(callerId);

        Ticket ticket = Ticket.builder()
                .title(request.title().trim())
                .description(request.description().trim())
                .category(request.category())
                .priority(request.priority())
                .status(TicketStatus.OPEN)
                .createdBy(creator)
                .build();

        Ticket saved = ticketRepository.save(ticket);

        /*
         * The audit trail opens with the creation event (TASK-012). oldStatus is null because
         * there is no previous state. Recording it here rather than only on later changes means
         * the history is a complete account of the ticket's life, not a partial one.
         */
        recordStatusChange(saved, null, TicketStatus.OPEN, creator, "Ticket created");

        log.info("Ticket {} created by user {}", saved.getId(), creator.getId());

        return ticketMapper.toResponse(saved, List.of(), loadHistory(saved.getId()));
    }

    // =====================================================================
    // Retrieval
    // =====================================================================

    /** One ticket in full, including its comments and audit trail. */
    @Transactional(readOnly = true)
    public TicketResponse getTicket(Long ticketId, Long callerId) {

        Ticket ticket = loadTicket(ticketId);
        User caller = loadUser(callerId);

        accessPolicy.ensureCanView(caller, ticket);

        List<Comment> comments = commentRepository.findByTicketIdOrderByCreatedAtAsc(ticketId);
        List<TicketStatusHistory> history = loadHistory(ticketId);

        return ticketMapper.toResponse(ticket, comments, history);
    }

    /**
     * A page of tickets, scoped to what the caller is allowed to see.
     *
     * <p>The scoping is applied as a {@code WHERE} clause, not as a filter over results already
     * fetched. Filtering after the fact would page incorrectly — a page of twenty rows could
     * come back with three visible ones — and would move every row in the table across the
     * network.
     *
     * @param mineOnly for an agent, restrict to tickets assigned to them (US-002: "assigned to me")
     */
    @Transactional(readOnly = true)
    public PageResponse<TicketSummaryResponse> listTickets(Long callerId,
                                                           TicketStatus status,
                                                           TicketCategory category,
                                                           TicketPriority priority,
                                                           String search,
                                                           boolean mineOnly,
                                                           Pageable pageable) {

        User caller = loadUser(callerId);

        /*
         * Each fragment is null when its filter was not supplied. They are collected, the nulls
         * dropped, and the remainder combined with AND. Adding a new optional filter is one
         * line here and one method on TicketSpecifications — no branching.
         */
        List<Specification<Ticket>> fragments = Stream.of(
                        visibilityScope(caller, mineOnly),
                        TicketSpecifications.hasStatus(status),
                        TicketSpecifications.hasCategory(category),
                        TicketSpecifications.hasPriority(priority),
                        TicketSpecifications.titleContains(search))
                .filter(Objects::nonNull)
                .toList();

        Page<Ticket> page = ticketRepository.findAll(Specification.allOf(fragments), pageable);

        return PageResponse.from(page, TicketSummaryResponse::from);
    }

    /**
     * Builds the row-level visibility restriction for the caller.
     *
     * <p>This is the single point at which "which tickets exist, as far as you are concerned"
     * is decided. Every list query goes through it.
     */
    private Specification<Ticket> visibilityScope(User caller, boolean mineOnly) {
        return switch (caller.getRole()) {
            // A customer sees exactly the tickets they raised.
            case CUSTOMER -> TicketSpecifications.createdBy(caller.getId());

            /*
             * An agent's default view is their own queue plus the unassigned pool they can pull
             * from. Passing ?mineOnly=true narrows it to strictly their own work, which is the
             * literal reading of US-002.
             */
            case AGENT -> mineOnly
                    ? TicketSpecifications.assignedTo(caller.getId())
                    : Specification.anyOf(
                            TicketSpecifications.assignedTo(caller.getId()),
                            TicketSpecifications.unassigned());

            // An administrator sees everything, and may still narrow to their own if they wish.
            case ADMIN -> mineOnly ? TicketSpecifications.assignedTo(caller.getId()) : null;
        };
    }

    // =====================================================================
    // US-002 — an agent manages their tickets
    // =====================================================================

    /**
     * Assigns a ticket to an agent (TASK-005).
     *
     * <p>The target must exist and must actually hold the {@code AGENT} role; assigning support
     * work to a customer account is meaningless and is rejected with 422 rather than silently
     * accepted.
     */
    @Transactional
    public TicketResponse assignTicket(Long ticketId, AssignTicketRequest request, Long callerId) {

        Ticket ticket = loadTicket(ticketId);
        User caller = loadUser(callerId);

        accessPolicy.ensureCanAssign(caller, ticket, request.agentId());

        User agent = userRepository.findById(request.agentId())
                .orElseThrow(() -> ResourceNotFoundException.of("User", request.agentId()));

        if (agent.getRole() != Role.AGENT) {
            throw new BusinessRuleViolationException(
                    "User %d is a %s and cannot be assigned tickets; only agents can"
                            .formatted(agent.getId(), agent.getRole()));
        }

        // A closed ticket is a finished record. Reassigning it would imply work that cannot happen.
        if (ticket.getStatus().isTerminal()) {
            throw new BusinessRuleViolationException(
                    "Ticket %d is %s and can no longer be assigned".formatted(ticketId, ticket.getStatus()));
        }

        ticket.setAssignedTo(agent);

        log.info("Ticket {} assigned to agent {} by user {}", ticketId, agent.getId(), callerId);

        /*
         * No explicit save() call. The ticket was loaded inside this transaction, so it is a
         * managed entity: Hibernate compares it against its original state at commit time and
         * issues the UPDATE automatically. This is the JPA "dirty checking" mechanism, and it is
         * why an accidental setter on a loaded entity really does write to the database.
         */
        return toFullResponse(ticket);
    }

    /**
     * Moves a ticket to a new status, enforcing the workflow (TASK-006, TASK-011, TASK-012).
     *
     * <p>Three things must all hold, and they are checked in this order deliberately:
     * <ol>
     *   <li>the caller is allowed to change this ticket's status;</li>
     *   <li>the requested transition is legal from the current status;</li>
     *   <li>the change is recorded in the audit trail.</li>
     * </ol>
     * Checking permission before validity means an unauthorised caller learns nothing about the
     * ticket's current state from the error they get back.
     */
    @Transactional
    public TicketResponse updateStatus(Long ticketId, UpdateStatusRequest request, Long callerId) {

        Ticket ticket = loadTicket(ticketId);
        User caller = loadUser(callerId);

        accessPolicy.ensureCanChangeStatus(caller, ticket);

        TicketStatus current = ticket.getStatus();
        TicketStatus target = request.status();

        // The rule itself lives on the enum; this is the single place that consults it.
        if (!current.canTransitionTo(target)) {
            throw new InvalidStatusTransitionException(current, target);
        }

        // An agent who resolves an unassigned ticket implicitly takes ownership of it,
        // so the audit trail never shows work done by nobody.
        if (!ticket.isAssigned() && caller.getRole() == Role.AGENT) {
            ticket.setAssignedTo(caller);
        }

        ticket.setStatus(target);
        recordStatusChange(ticket, current, target, caller, request.note());

        log.info("Ticket {} moved from {} to {} by user {}", ticketId, current, target, callerId);

        return toFullResponse(ticket);
    }

    /** Re-prioritises a ticket (TASK-007). */
    @Transactional
    public TicketResponse updatePriority(Long ticketId, UpdatePriorityRequest request, Long callerId) {

        Ticket ticket = loadTicket(ticketId);
        User caller = loadUser(callerId);

        accessPolicy.ensureCanChangePriority(caller, ticket);

        if (ticket.getStatus().isTerminal()) {
            throw new BusinessRuleViolationException(
                    "Ticket %d is %s and can no longer be modified".formatted(ticketId, ticket.getStatus()));
        }

        log.info("Ticket {} priority changed from {} to {} by user {}",
                ticketId, ticket.getPriority(), request.priority(), callerId);

        ticket.setPriority(request.priority());

        return toFullResponse(ticket);
    }

    // =====================================================================
    // Helpers
    // =====================================================================

    /**
     * Appends one row to the audit trail (TASK-012).
     *
     * <p>Private and called from every mutating path, so a status can never change without the
     * change being recorded. That is the property an audit trail has to have to be worth
     * anything.
     */
    private void recordStatusChange(Ticket ticket,
                                    TicketStatus oldStatus,
                                    TicketStatus newStatus,
                                    User changedBy,
                                    String note) {

        TicketStatusHistory entry = TicketStatusHistory.builder()
                .ticket(ticket)
                .oldStatus(oldStatus)
                .newStatus(newStatus)
                .changedBy(changedBy)
                .note(note == null || note.isBlank() ? null : note.trim())
                .build();

        statusHistoryRepository.save(entry);
    }

    private TicketResponse toFullResponse(Ticket ticket) {
        /*
         * flush() pushes the pending INSERT/UPDATE statements to the database now, so that the
         * history rows written moments ago are visible to the query below. Without it, Hibernate
         * may still be holding them in the persistence context and the response would omit the
         * change we just made.
         */
        ticketRepository.flush();

        return ticketMapper.toResponse(
                ticket,
                commentRepository.findByTicketIdOrderByCreatedAtAsc(ticket.getId()),
                loadHistory(ticket.getId()));
    }

    private List<TicketStatusHistory> loadHistory(Long ticketId) {
        return statusHistoryRepository.findByTicketIdOrderByChangedAtAsc(ticketId);
    }

    private Ticket loadTicket(Long ticketId) {
        return ticketRepository.findWithUsersById(ticketId)
                .orElseThrow(() -> ResourceNotFoundException.of("Ticket", ticketId));
    }

    private User loadUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> ResourceNotFoundException.of("User", userId));
    }
}
