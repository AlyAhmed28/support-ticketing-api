package com.aly.ticketing.service;

import com.aly.ticketing.domain.entity.Ticket;
import com.aly.ticketing.domain.entity.User;
import com.aly.ticketing.domain.enums.Role;
import com.aly.ticketing.domain.enums.TicketStatus;
import com.aly.ticketing.exception.ForbiddenOperationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the permission rules (TASK-009).
 *
 * <p>Authorization is the code most worth testing exhaustively: a bug here is not a wrong
 * number on a screen, it is one customer reading another customer's data. Every rule in the
 * table on {@link TicketAccessPolicy} has a test that it permits the right people, and a test
 * that it refuses the wrong ones.
 */
@DisplayName("TicketAccessPolicy")
class TicketAccessPolicyTest {

    private TicketAccessPolicy policy;

    private User customer;
    private User otherCustomer;
    private User assignedAgent;
    private User otherAgent;
    private User admin;

    @BeforeEach
    void setUp() {
        policy = new TicketAccessPolicy();

        customer = user(1L, Role.CUSTOMER);
        otherCustomer = user(2L, Role.CUSTOMER);
        assignedAgent = user(10L, Role.AGENT);
        otherAgent = user(11L, Role.AGENT);
        admin = user(99L, Role.ADMIN);
    }

    // ------------------------------------------------------------------
    // Fixtures
    // ------------------------------------------------------------------

    private User user(Long id, Role role) {
        return User.builder()
                .id(id)
                .fullName("User " + id)
                .email("user%d@test.com".formatted(id))
                .password("irrelevant")
                .role(role)
                .build();
    }

    /** A ticket raised by {@link #customer} and assigned to {@link #assignedAgent}. */
    private Ticket assignedTicket() {
        return Ticket.builder()
                .id(100L)
                .title("Cannot log in")
                .status(TicketStatus.IN_PROGRESS)
                .createdBy(customer)
                .assignedTo(assignedAgent)
                .build();
    }

    /** A ticket raised by {@link #customer} that nobody has picked up. */
    private Ticket unassignedTicket() {
        return Ticket.builder()
                .id(101L)
                .title("Invoice is wrong")
                .status(TicketStatus.OPEN)
                .createdBy(customer)
                .build();
    }

    @Nested
    @DisplayName("viewing")
    class Viewing {

        @Test
        void ownerCanViewTheirOwnTicket() {
            assertThatCode(() -> policy.ensureCanView(customer, assignedTicket()))
                    .doesNotThrowAnyException();
        }

        @Test
        void anotherCustomerCannotViewSomebodyElsesTicket() {
            assertThatThrownBy(() -> policy.ensureCanView(otherCustomer, assignedTicket()))
                    .isInstanceOf(ForbiddenOperationException.class);
        }

        @Test
        void assignedAgentCanView() {
            assertThatCode(() -> policy.ensureCanView(assignedAgent, assignedTicket()))
                    .doesNotThrowAnyException();
        }

        @Test
        void anotherAgentCannotViewAnAssignedTicket() {
            assertThatThrownBy(() -> policy.ensureCanView(otherAgent, assignedTicket()))
                    .isInstanceOf(ForbiddenOperationException.class);
        }

        @Test
        void anyAgentCanViewTheUnassignedQueue() {
            assertThatCode(() -> policy.ensureCanView(otherAgent, unassignedTicket()))
                    .doesNotThrowAnyException();
        }

        @Test
        void adminCanViewAnything() {
            assertThatCode(() -> policy.ensureCanView(admin, assignedTicket()))
                    .doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("changing status")
    class ChangingStatus {

        @Test
        void customerCannotChangeStatusEvenOnTheirOwnTicket() {
            assertThatThrownBy(() -> policy.ensureCanChangeStatus(customer, assignedTicket()))
                    .isInstanceOf(ForbiddenOperationException.class)
                    .hasMessageContaining("Only support agents and administrators");
        }

        @Test
        void assignedAgentCanChangeStatus() {
            assertThatCode(() -> policy.ensureCanChangeStatus(assignedAgent, assignedTicket()))
                    .doesNotThrowAnyException();
        }

        @Test
        void anotherAgentCannotChangeStatusOfSomebodyElsesTicket() {
            assertThatThrownBy(() -> policy.ensureCanChangeStatus(otherAgent, assignedTicket()))
                    .isInstanceOf(ForbiddenOperationException.class)
                    .hasMessageContaining("assigned to you");
        }

        @Test
        void anyAgentCanPickUpAnUnassignedTicket() {
            assertThatCode(() -> policy.ensureCanChangeStatus(otherAgent, unassignedTicket()))
                    .doesNotThrowAnyException();
        }

        @Test
        void adminCanChangeAnyStatus() {
            assertThatCode(() -> policy.ensureCanChangeStatus(admin, assignedTicket()))
                    .doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("changing priority")
    class ChangingPriority {

        @Test
        void customerCannotChangePriority() {
            assertThatThrownBy(() -> policy.ensureCanChangePriority(customer, assignedTicket()))
                    .isInstanceOf(ForbiddenOperationException.class);
        }

        @Test
        void assignedAgentCanChangePriority() {
            assertThatCode(() -> policy.ensureCanChangePriority(assignedAgent, assignedTicket()))
                    .doesNotThrowAnyException();
        }

        @Test
        void unassignedAgentCannotChangePriorityOfAnotherAgentsTicket() {
            assertThatThrownBy(() -> policy.ensureCanChangePriority(otherAgent, assignedTicket()))
                    .isInstanceOf(ForbiddenOperationException.class);
        }
    }

    @Nested
    @DisplayName("assigning")
    class Assigning {

        @Test
        void adminCanAssignToAnyAgent() {
            assertThatCode(() -> policy.ensureCanAssign(admin, unassignedTicket(), assignedAgent.getId()))
                    .doesNotThrowAnyException();
        }

        @Test
        void agentCanClaimAnUnassignedTicketForThemselves() {
            assertThatCode(() -> policy.ensureCanAssign(otherAgent, unassignedTicket(), otherAgent.getId()))
                    .doesNotThrowAnyException();
        }

        @Test
        void agentCannotAssignWorkToAColleague() {
            assertThatThrownBy(() -> policy.ensureCanAssign(otherAgent, unassignedTicket(), assignedAgent.getId()))
                    .isInstanceOf(ForbiddenOperationException.class)
                    .hasMessageContaining("only assign a ticket to yourself");
        }

        @Test
        void agentCannotTakeATicketAlreadyOwnedByAColleague() {
            assertThatThrownBy(() -> policy.ensureCanAssign(otherAgent, assignedTicket(), otherAgent.getId()))
                    .isInstanceOf(ForbiddenOperationException.class)
                    .hasMessageContaining("already assigned");
        }

        @Test
        void customerCannotAssignAtAll() {
            assertThatThrownBy(() -> policy.ensureCanAssign(customer, unassignedTicket(), assignedAgent.getId()))
                    .isInstanceOf(ForbiddenOperationException.class);
        }
    }

    @Nested
    @DisplayName("commenting")
    class Commenting {

        @Test
        void ownerCanComment() {
            assertThatCode(() -> policy.ensureCanComment(customer, assignedTicket()))
                    .doesNotThrowAnyException();
        }

        @Test
        void assignedAgentCanComment() {
            assertThatCode(() -> policy.ensureCanComment(assignedAgent, assignedTicket()))
                    .doesNotThrowAnyException();
        }

        @Test
        void uninvolvedAgentCannotComment() {
            assertThatThrownBy(() -> policy.ensureCanComment(otherAgent, assignedTicket()))
                    .isInstanceOf(ForbiddenOperationException.class);
        }

        @Test
        void uninvolvedCustomerCannotComment() {
            assertThatThrownBy(() -> policy.ensureCanComment(otherCustomer, assignedTicket()))
                    .isInstanceOf(ForbiddenOperationException.class);
        }
    }
}
