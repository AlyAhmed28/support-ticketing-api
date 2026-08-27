package com.aly.ticketing.controller;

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
import com.aly.ticketing.security.AppUserPrincipal;
import com.aly.ticketing.service.TicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;

/**
 * The ticket endpoints.
 *
 * <p>Controllers here are deliberately thin. Each one binds and validates the HTTP request,
 * calls exactly one service method, and chooses a status code. There is no business logic, no
 * {@code try/catch} and no repository access — those belong to the service layer and the global
 * exception handler respectively. A controller that stays this small is one that never needs a
 * test of its own beyond checking the wiring.
 */
@RestController
@RequestMapping("/api/v1/tickets")
@RequiredArgsConstructor
@Tag(name = "Tickets", description = "Create, browse and manage support tickets")
@SecurityRequirement(name = "bearerAuth")
public class TicketController {

    private final TicketService ticketService;

    // =====================================================================
    // US-001
    // =====================================================================

    /**
     * Creates a ticket (TASK-002).
     *
     * <p>{@code @AuthenticationPrincipal} injects the object the JWT filter placed in the
     * security context. This is why the request body has no {@code createdBy} field: the owner
     * is taken from the verified token, which a caller cannot forge, rather than from the
     * payload, which they can.
     *
     * <p>The response carries a {@code Location} header pointing at the new resource, which is
     * what a 201 is expected to do.
     */
    @PostMapping
    @Operation(summary = "Create a support ticket (customer)")
    public ResponseEntity<TicketResponse> createTicket(
            @Valid @RequestBody CreateTicketRequest request,
            @AuthenticationPrincipal AppUserPrincipal principal,
            UriComponentsBuilder uriBuilder) {

        TicketResponse created = ticketService.createTicket(request, principal.getId());

        URI location = uriBuilder.path("/api/v1/tickets/{id}")
                .buildAndExpand(created.id())
                .toUri();

        return ResponseEntity.created(location).body(created);
    }

    // =====================================================================
    // Retrieval
    // =====================================================================

    /**
     * Lists tickets visible to the caller, with optional filters.
     *
     * <p>{@code @PageableDefault} supplies sensible defaults so that an unparameterised call
     * cannot accidentally ask for every row in the table. The client may override with
     * {@code ?page=1&size=50&sort=priority,desc}.
     */
    @GetMapping
    @Operation(summary = "List tickets visible to the current user")
    public ResponseEntity<PageResponse<TicketSummaryResponse>> listTickets(
            @AuthenticationPrincipal AppUserPrincipal principal,
            @Parameter(description = "Filter by status") @RequestParam(required = false) TicketStatus status,
            @Parameter(description = "Filter by category") @RequestParam(required = false) TicketCategory category,
            @Parameter(description = "Filter by priority") @RequestParam(required = false) TicketPriority priority,
            @Parameter(description = "Case-insensitive search in the title") @RequestParam(required = false) String search,
            @Parameter(description = "Agents: restrict to tickets assigned to me")
            @RequestParam(defaultValue = "false") boolean mineOnly,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {

        return ResponseEntity.ok(ticketService.listTickets(
                principal.getId(), status, category, priority, search, mineOnly, pageable));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Fetch one ticket with its comments and status history")
    public ResponseEntity<TicketResponse> getTicket(
            @PathVariable Long id,
            @AuthenticationPrincipal AppUserPrincipal principal) {

        return ResponseEntity.ok(ticketService.getTicket(id, principal.getId()));
    }

    // =====================================================================
    // US-002
    // =====================================================================

    /**
     * Assigns a ticket to an agent (TASK-005).
     *
     * <p>{@code PATCH} rather than {@code PUT}: this modifies one field of the ticket. {@code PUT}
     * carries the expectation that the body is a complete replacement of the resource, which
     * would mean a client could blank out the description by omitting it.
     */
    @PatchMapping("/{id}/assignee")
    @Operation(summary = "Assign a ticket to an agent (admin, or an agent claiming it)")
    public ResponseEntity<TicketResponse> assignTicket(
            @PathVariable Long id,
            @Valid @RequestBody AssignTicketRequest request,
            @AuthenticationPrincipal AppUserPrincipal principal) {

        return ResponseEntity.ok(ticketService.assignTicket(id, request, principal.getId()));
    }

    /** Moves a ticket to a new status, subject to the workflow rules (TASK-006). */
    @PatchMapping("/{id}/status")
    @Operation(summary = "Change ticket status; rejected with 409 if the transition is not allowed")
    public ResponseEntity<TicketResponse> updateStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateStatusRequest request,
            @AuthenticationPrincipal AppUserPrincipal principal) {

        return ResponseEntity.ok(ticketService.updateStatus(id, request, principal.getId()));
    }

    /** Re-prioritises a ticket (TASK-007). */
    @PatchMapping("/{id}/priority")
    @Operation(summary = "Change ticket priority")
    public ResponseEntity<TicketResponse> updatePriority(
            @PathVariable Long id,
            @Valid @RequestBody UpdatePriorityRequest request,
            @AuthenticationPrincipal AppUserPrincipal principal) {

        return ResponseEntity.ok(ticketService.updatePriority(id, request, principal.getId()));
    }

    /**
     * The set of transitions currently legal for a ticket (TASK-010).
     *
     * <p>Exposed so a user interface can render only the actions that will succeed. Convenient,
     * and never load-bearing: the server re-checks the rule on the actual status change.
     */
    @GetMapping("/{id}/allowed-transitions")
    @Operation(summary = "List the status transitions currently available for a ticket")
    public ResponseEntity<java.util.Set<TicketStatus>> allowedTransitions(
            @PathVariable Long id,
            @AuthenticationPrincipal AppUserPrincipal principal) {

        return ResponseEntity.status(HttpStatus.OK)
                .body(ticketService.getTicket(id, principal.getId()).allowedTransitions());
    }
}
