package com.aly.ticketing.service;

import com.aly.ticketing.domain.entity.Ticket;
import com.aly.ticketing.domain.entity.TicketStatusHistory;
import com.aly.ticketing.domain.entity.User;
import com.aly.ticketing.domain.enums.Role;
import com.aly.ticketing.domain.enums.TicketCategory;
import com.aly.ticketing.domain.enums.TicketPriority;
import com.aly.ticketing.domain.enums.TicketStatus;
import com.aly.ticketing.dto.request.AssignTicketRequest;
import com.aly.ticketing.dto.request.CreateTicketRequest;
import com.aly.ticketing.dto.request.UpdateStatusRequest;
import com.aly.ticketing.dto.response.TicketResponse;
import com.aly.ticketing.exception.BusinessRuleViolationException;
import com.aly.ticketing.exception.ForbiddenOperationException;
import com.aly.ticketing.exception.InvalidStatusTransitionException;
import com.aly.ticketing.exception.ResourceNotFoundException;
import com.aly.ticketing.repository.CommentRepository;
import com.aly.ticketing.repository.TicketRepository;
import com.aly.ticketing.repository.TicketStatusHistoryRepository;
import com.aly.ticketing.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for {@link TicketService}.
 *
 * <p>The repositories are mocked, so nothing here touches a database and the tests run in
 * milliseconds. {@link TicketAccessPolicy} and {@link TicketMapper} are used for real rather
 * than mocked: they have no I/O, and mocking them would mean the tests assert that the service
 * calls a collaborator rather than that the resulting behaviour is correct.
 *
 * <p>{@code @ExtendWith(MockitoExtension.class)} creates the {@code @Mock} fields and, by
 * default, fails the test if a stub is declared but never used — which catches tests that have
 * silently stopped exercising the path they claim to.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TicketService")
class TicketServiceTest {

    @Mock private TicketRepository ticketRepository;
    @Mock private UserRepository userRepository;
    @Mock private CommentRepository commentRepository;
    @Mock private TicketStatusHistoryRepository statusHistoryRepository;

    private TicketService ticketService;

    private User customer;
    private User agent;
    private User otherAgent;

    @BeforeEach
    void setUp() {
        ticketService = new TicketService(
                ticketRepository,
                userRepository,
                commentRepository,
                statusHistoryRepository,
                new TicketAccessPolicy(),
                new TicketMapper());

        customer = user(1L, Role.CUSTOMER);
        agent = user(10L, Role.AGENT);
        otherAgent = user(11L, Role.AGENT);
    }

    // ------------------------------------------------------------------
    // Fixtures
    // ------------------------------------------------------------------

    private User user(Long id, Role role) {
        return User.builder()
                .id(id)
                .fullName("User " + id)
                .email("user%d@test.com".formatted(id))
                .password("hashed")
                .role(role)
                .build();
    }

    private Ticket ticket(TicketStatus status, User assignee) {
        return Ticket.builder()
                .id(100L)
                .title("Payment failed at checkout")
                .description("Card is declined every time I try to pay.")
                .category(TicketCategory.BILLING)
                .priority(TicketPriority.HIGH)
                .status(status)
                .createdBy(customer)
                .assignedTo(assignee)
                .build();
    }

    // ==================================================================
    // US-001
    // ==================================================================

    @Nested
    @DisplayName("createTicket")
    class CreateTicket {

        @Test
        @DisplayName("always starts a new ticket as OPEN, owned by the caller and unassigned")
        void createsTicketInOpenState() {
            when(userRepository.findById(1L)).thenReturn(Optional.of(customer));
            when(ticketRepository.save(any(Ticket.class))).thenAnswer(call -> call.getArgument(0));
            when(statusHistoryRepository.findByTicketIdOrderByChangedAtAsc(any())).thenReturn(List.of());

            CreateTicketRequest request = new CreateTicketRequest(
                    "Payment failed at checkout",
                    "My card is declined every time I try to pay.",
                    TicketCategory.BILLING,
                    TicketPriority.HIGH);

            TicketResponse response = ticketService.createTicket(request, customer.getId());

            assertThat(response.status()).isEqualTo(TicketStatus.OPEN);
            assertThat(response.createdBy().id()).isEqualTo(customer.getId());
            assertThat(response.assignedTo()).isNull();
        }

        @Test
        @DisplayName("opens the audit trail with a creation entry whose previous status is null")
        void recordsCreationInStatusHistory() {
            when(userRepository.findById(1L)).thenReturn(Optional.of(customer));
            when(ticketRepository.save(any(Ticket.class))).thenAnswer(call -> call.getArgument(0));
            when(statusHistoryRepository.findByTicketIdOrderByChangedAtAsc(any())).thenReturn(List.of());

            ticketService.createTicket(new CreateTicketRequest(
                    "Payment failed at checkout",
                    "My card is declined every time I try to pay.",
                    TicketCategory.BILLING,
                    TicketPriority.HIGH), customer.getId());

            // ArgumentCaptor records the object the service actually passed to the mock, so the
            // assertion is about the value written, not merely that a call happened.
            ArgumentCaptor<TicketStatusHistory> captor = ArgumentCaptor.forClass(TicketStatusHistory.class);
            verify(statusHistoryRepository).save(captor.capture());

            TicketStatusHistory entry = captor.getValue();
            assertThat(entry.getOldStatus()).isNull();
            assertThat(entry.getNewStatus()).isEqualTo(TicketStatus.OPEN);
            assertThat(entry.getChangedBy()).isEqualTo(customer);
        }
    }

    // ==================================================================
    // US-003
    // ==================================================================

    @Nested
    @DisplayName("updateStatus")
    class UpdateStatus {

        @Test
        @DisplayName("performs a legal transition and records it")
        void appliesValidTransition() {
            Ticket existing = ticket(TicketStatus.OPEN, agent);
            when(ticketRepository.findWithUsersById(100L)).thenReturn(Optional.of(existing));
            when(userRepository.findById(10L)).thenReturn(Optional.of(agent));
            when(commentRepository.findByTicketIdOrderByCreatedAtAsc(100L)).thenReturn(List.of());
            when(statusHistoryRepository.findByTicketIdOrderByChangedAtAsc(100L)).thenReturn(List.of());

            TicketResponse response = ticketService.updateStatus(
                    100L, new UpdateStatusRequest(TicketStatus.IN_PROGRESS, "Investigating"), agent.getId());

            assertThat(response.status()).isEqualTo(TicketStatus.IN_PROGRESS);
            assertThat(existing.getStatus()).isEqualTo(TicketStatus.IN_PROGRESS);

            ArgumentCaptor<TicketStatusHistory> captor = ArgumentCaptor.forClass(TicketStatusHistory.class);
            verify(statusHistoryRepository).save(captor.capture());
            assertThat(captor.getValue().getOldStatus()).isEqualTo(TicketStatus.OPEN);
            assertThat(captor.getValue().getNewStatus()).isEqualTo(TicketStatus.IN_PROGRESS);
            assertThat(captor.getValue().getNote()).isEqualTo("Investigating");
        }

        @Test
        @DisplayName("rejects OPEN -> RESOLVED, leaving the ticket untouched (TASK-011)")
        void rejectsIllegalTransition() {
            Ticket existing = ticket(TicketStatus.OPEN, agent);
            when(ticketRepository.findWithUsersById(100L)).thenReturn(Optional.of(existing));
            when(userRepository.findById(10L)).thenReturn(Optional.of(agent));

            assertThatThrownBy(() -> ticketService.updateStatus(
                    100L, new UpdateStatusRequest(TicketStatus.RESOLVED, null), agent.getId()))
                    .isInstanceOf(InvalidStatusTransitionException.class)
                    .hasMessageContaining("Cannot transition ticket from OPEN to RESOLVED");

            // The status must not have changed, and nothing may have been written to the trail.
            assertThat(existing.getStatus()).isEqualTo(TicketStatus.OPEN);
            verify(statusHistoryRepository, never()).save(any());
        }

        @Test
        @DisplayName("refuses to move a CLOSED ticket, because CLOSED is terminal")
        void rejectsTransitionOutOfTerminalState() {
            Ticket existing = ticket(TicketStatus.CLOSED, agent);
            when(ticketRepository.findWithUsersById(100L)).thenReturn(Optional.of(existing));
            when(userRepository.findById(10L)).thenReturn(Optional.of(agent));

            assertThatThrownBy(() -> ticketService.updateStatus(
                    100L, new UpdateStatusRequest(TicketStatus.OPEN, null), agent.getId()))
                    .isInstanceOf(InvalidStatusTransitionException.class)
                    .hasMessageContaining("terminal");
        }

        @Test
        @DisplayName("checks permission before the transition rule, so a stranger learns nothing about the ticket")
        void checksPermissionBeforeValidity() {
            Ticket existing = ticket(TicketStatus.OPEN, agent);
            when(ticketRepository.findWithUsersById(100L)).thenReturn(Optional.of(existing));
            when(userRepository.findById(1L)).thenReturn(Optional.of(customer));

            // The customer requests an invalid transition. The response must be about
            // permission, not about the workflow.
            assertThatThrownBy(() -> ticketService.updateStatus(
                    100L, new UpdateStatusRequest(TicketStatus.RESOLVED, null), customer.getId()))
                    .isInstanceOf(ForbiddenOperationException.class);
        }

        @Test
        @DisplayName("an agent moving an unassigned ticket takes ownership of it")
        void claimsUnassignedTicketOnStatusChange() {
            Ticket existing = ticket(TicketStatus.OPEN, null);
            when(ticketRepository.findWithUsersById(100L)).thenReturn(Optional.of(existing));
            when(userRepository.findById(11L)).thenReturn(Optional.of(otherAgent));
            when(commentRepository.findByTicketIdOrderByCreatedAtAsc(100L)).thenReturn(List.of());
            when(statusHistoryRepository.findByTicketIdOrderByChangedAtAsc(100L)).thenReturn(List.of());

            ticketService.updateStatus(
                    100L, new UpdateStatusRequest(TicketStatus.IN_PROGRESS, null), otherAgent.getId());

            assertThat(existing.getAssignedTo()).isEqualTo(otherAgent);
        }

        @Test
        @DisplayName("404 when the ticket does not exist")
        void throwsWhenTicketMissing() {
            when(ticketRepository.findWithUsersById(999L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> ticketService.updateStatus(
                    999L, new UpdateStatusRequest(TicketStatus.CLOSED, null), agent.getId()))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Ticket not found with id 999");
        }
    }

    // ==================================================================
    // US-002
    // ==================================================================

    @Nested
    @DisplayName("assignTicket")
    class AssignTicket {

        @Test
        @DisplayName("an agent may claim an unassigned ticket")
        void agentClaimsUnassignedTicket() {
            Ticket existing = ticket(TicketStatus.OPEN, null);
            when(ticketRepository.findWithUsersById(100L)).thenReturn(Optional.of(existing));
            when(userRepository.findById(10L)).thenReturn(Optional.of(agent));
            when(commentRepository.findByTicketIdOrderByCreatedAtAsc(100L)).thenReturn(List.of());
            when(statusHistoryRepository.findByTicketIdOrderByChangedAtAsc(100L)).thenReturn(List.of());

            TicketResponse response = ticketService.assignTicket(
                    100L, new AssignTicketRequest(agent.getId()), agent.getId());

            assertThat(response.assignedTo().id()).isEqualTo(agent.getId());
        }

        @Test
        @DisplayName("a ticket cannot be assigned to a customer account")
        void rejectsAssignmentToNonAgent() {
            Ticket existing = ticket(TicketStatus.OPEN, null);
            User admin = user(99L, Role.ADMIN);
            when(ticketRepository.findWithUsersById(100L)).thenReturn(Optional.of(existing));
            when(userRepository.findById(99L)).thenReturn(Optional.of(admin));
            when(userRepository.findById(1L)).thenReturn(Optional.of(customer));

            assertThatThrownBy(() -> ticketService.assignTicket(
                    100L, new AssignTicketRequest(customer.getId()), admin.getId()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("cannot be assigned tickets");
        }

        @Test
        @DisplayName("a closed ticket can no longer be assigned")
        void rejectsAssignmentOfClosedTicket() {
            Ticket existing = ticket(TicketStatus.CLOSED, null);
            User admin = user(99L, Role.ADMIN);
            when(ticketRepository.findWithUsersById(100L)).thenReturn(Optional.of(existing));
            when(userRepository.findById(99L)).thenReturn(Optional.of(admin));
            when(userRepository.findById(10L)).thenReturn(Optional.of(agent));

            assertThatThrownBy(() -> ticketService.assignTicket(
                    100L, new AssignTicketRequest(agent.getId()), admin.getId()))
                    .isInstanceOf(BusinessRuleViolationException.class)
                    .hasMessageContaining("can no longer be assigned");
        }
    }
}
