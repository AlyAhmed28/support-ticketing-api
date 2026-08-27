package com.aly.ticketing.integration;

import com.aly.ticketing.domain.entity.Ticket;
import com.aly.ticketing.domain.entity.User;
import com.aly.ticketing.domain.enums.Role;
import com.aly.ticketing.domain.enums.TicketCategory;
import com.aly.ticketing.domain.enums.TicketPriority;
import com.aly.ticketing.domain.enums.TicketStatus;
import com.aly.ticketing.dto.request.AssignTicketRequest;
import com.aly.ticketing.dto.request.CreateCommentRequest;
import com.aly.ticketing.dto.request.CreateTicketRequest;
import com.aly.ticketing.dto.request.LoginRequest;
import com.aly.ticketing.dto.request.RegisterRequest;
import com.aly.ticketing.dto.request.UpdatePriorityRequest;
import com.aly.ticketing.dto.request.UpdateStatusRequest;
import com.aly.ticketing.repository.TicketRepository;
import com.aly.ticketing.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end tests over the real HTTP layer.
 *
 * <p>Where {@code TicketServiceTest} checks the rules in isolation, these tests check that
 * everything is wired together: JSON deserialisation, Bean Validation, the security filter
 * chain, the service, Hibernate, and the error handler. A bug in the wiring — a missing
 * {@code @Valid}, an endpoint left unprotected — is invisible to a unit test and caught here.
 *
 * <p>{@code @SpringBootTest} starts the full application context; {@code @AutoConfigureMockMvc}
 * lets requests be issued against it without binding a real TCP port, which is both faster and
 * immune to a port already being in use.
 *
 * <p>{@code @Transactional} on the class rolls back the database after every test, so tests
 * cannot leak state into one another and can be run in any order.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@DisplayName("Ticket API")
class TicketApiIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private TicketRepository ticketRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private static final String PASSWORD = "Password123!";

    private String customerToken;
    private String agentToken;
    private String otherAgentToken;
    private String adminToken;
    private Long agentId;
    private Long otherAgentId;

    @BeforeEach
    void setUp() throws Exception {
        userRepository.deleteAll();

        User customer = createUser("customer@test.com", Role.CUSTOMER);
        User agent = createUser("agent@test.com", Role.AGENT);
        User otherAgent = createUser("agent2@test.com", Role.AGENT);
        createUser("admin@test.com", Role.ADMIN);

        agentId = agent.getId();
        otherAgentId = otherAgent.getId();

        customerToken = login(customer.getEmail());
        agentToken = login("agent@test.com");
        otherAgentToken = login("agent2@test.com");
        adminToken = login("admin@test.com");
    }

    // ==================================================================
    // US-001 — a customer creates a ticket
    // ==================================================================

    @Nested
    @DisplayName("US-001 creating a ticket")
    class CreatingTickets {

        @Test
        @DisplayName("returns 201 with the ticket OPEN, owned by the caller and unassigned")
        void customerCreatesTicket() throws Exception {
            mockMvc.perform(post("/api/v1/tickets")
                            .header("Authorization", "Bearer " + customerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(new CreateTicketRequest(
                                    "Cannot reset my password",
                                    "The reset email never arrives, I have tried three times.",
                                    TicketCategory.ACCOUNT,
                                    TicketPriority.HIGH))))
                    .andExpect(status().isCreated())
                    .andExpect(header().exists("Location"))
                    .andExpect(jsonPath("$.status").value("OPEN"))
                    .andExpect(jsonPath("$.assignedTo").doesNotExist())
                    .andExpect(jsonPath("$.createdBy.email").value("customer@test.com"))
                    // The audit trail opens with the creation event (TASK-012).
                    .andExpect(jsonPath("$.statusHistory.length()").value(1))
                    .andExpect(jsonPath("$.statusHistory[0].newStatus").value("OPEN"));
        }

        @Test
        @DisplayName("rejects a request with no token as 401")
        void requiresAuthentication() throws Exception {
            mockMvc.perform(post("/api/v1/tickets")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(validTicketRequest())))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("rejects a forged token as 401")
        void rejectsTamperedToken() throws Exception {
            mockMvc.perform(post("/api/v1/tickets")
                            .header("Authorization", "Bearer not.a.real.token")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(validTicketRequest())))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        @DisplayName("returns 403 when an agent tries to raise a ticket")
        void agentCannotCreateTicket() throws Exception {
            mockMvc.perform(post("/api/v1/tickets")
                            .header("Authorization", "Bearer " + agentToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(validTicketRequest())))
                    .andExpect(status().isForbidden());
        }

        // ------------------------ TASK-005 validation ------------------------

        @Test
        @DisplayName("returns 400 and names every invalid field")
        void rejectsInvalidPayload() throws Exception {
            mockMvc.perform(post("/api/v1/tickets")
                            .header("Authorization", "Bearer " + customerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "ab", "description": "short", "category": "ACCOUNT", "priority": "HIGH"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("Validation Failed"))
                    .andExpect(jsonPath("$.fieldErrors.length()").value(2));
        }

        @Test
        @DisplayName("returns 400 for a category outside the permitted set")
        void rejectsUnknownEnumValue() throws Exception {
            mockMvc.perform(post("/api/v1/tickets")
                            .header("Authorization", "Bearer " + customerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {"title": "A valid title here", "description": "A description long enough to pass.",
                                     "category": "SOMETHING_ELSE", "priority": "HIGH"}
                                    """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("Malformed Request"));
        }
    }

    // ==================================================================
    // US-002 — an agent manages tickets
    // ==================================================================

    @Nested
    @DisplayName("US-002 managing tickets")
    class ManagingTickets {

        @Test
        @DisplayName("an agent can claim an unassigned ticket (TASK-005)")
        void agentClaimsTicket() throws Exception {
            Long ticketId = createTicketAsCustomer();

            mockMvc.perform(patch("/api/v1/tickets/{id}/assignee", ticketId)
                            .header("Authorization", "Bearer " + agentToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(new AssignTicketRequest(agentId))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.assignedTo.email").value("agent@test.com"));
        }

        @Test
        @DisplayName("an agent cannot assign work to a colleague (TASK-009)")
        void agentCannotAssignToAnotherAgent() throws Exception {
            Long ticketId = createTicketAsCustomer();

            mockMvc.perform(patch("/api/v1/tickets/{id}/assignee", ticketId)
                            .header("Authorization", "Bearer " + agentToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(new AssignTicketRequest(otherAgentId))))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("an admin can assign any ticket to any agent")
        void adminAssignsTicket() throws Exception {
            Long ticketId = createTicketAsCustomer();

            mockMvc.perform(patch("/api/v1/tickets/{id}/assignee", ticketId)
                            .header("Authorization", "Bearer " + adminToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(new AssignTicketRequest(otherAgentId))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.assignedTo.email").value("agent2@test.com"));
        }

        @Test
        @DisplayName("an agent can update the priority of their own ticket (TASK-007)")
        void agentUpdatesPriority() throws Exception {
            Long ticketId = createTicketAsCustomer();
            claimTicket(ticketId, agentToken, agentId);

            mockMvc.perform(patch("/api/v1/tickets/{id}/priority", ticketId)
                            .header("Authorization", "Bearer " + agentToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(new UpdatePriorityRequest(TicketPriority.URGENT))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.priority").value("URGENT"));
        }

        @Test
        @DisplayName("a customer cannot change priority (TASK-009)")
        void customerCannotUpdatePriority() throws Exception {
            Long ticketId = createTicketAsCustomer();

            mockMvc.perform(patch("/api/v1/tickets/{id}/priority", ticketId)
                            .header("Authorization", "Bearer " + customerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(new UpdatePriorityRequest(TicketPriority.URGENT))))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("an agent cannot touch a ticket assigned to a colleague (TASK-009)")
        void agentCannotModifyAnotherAgentsTicket() throws Exception {
            Long ticketId = createTicketAsCustomer();
            claimTicket(ticketId, agentToken, agentId);

            mockMvc.perform(patch("/api/v1/tickets/{id}/status", ticketId)
                            .header("Authorization", "Bearer " + otherAgentToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(new UpdateStatusRequest(TicketStatus.CLOSED, null))))
                    .andExpect(status().isForbidden());
        }

        // ------------------------ TASK-008 comments ------------------------

        @Test
        @DisplayName("the ticket owner and the assigned agent can both comment")
        void involvedPartiesCanComment() throws Exception {
            Long ticketId = createTicketAsCustomer();
            claimTicket(ticketId, agentToken, agentId);

            mockMvc.perform(post("/api/v1/tickets/{id}/comments", ticketId)
                            .header("Authorization", "Bearer " + customerToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(new CreateCommentRequest("Any update on this?"))))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.author.email").value("customer@test.com"));

            mockMvc.perform(post("/api/v1/tickets/{id}/comments", ticketId)
                            .header("Authorization", "Bearer " + agentToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(new CreateCommentRequest("Looking into it now."))))
                    .andExpect(status().isCreated());

            mockMvc.perform(get("/api/v1/tickets/{id}/comments", ticketId)
                            .header("Authorization", "Bearer " + customerToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(2));
        }

        @Test
        @DisplayName("an uninvolved agent cannot comment")
        void uninvolvedAgentCannotComment() throws Exception {
            Long ticketId = createTicketAsCustomer();
            claimTicket(ticketId, agentToken, agentId);

            mockMvc.perform(post("/api/v1/tickets/{id}/comments", ticketId)
                            .header("Authorization", "Bearer " + otherAgentToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(new CreateCommentRequest("Butting in."))))
                    .andExpect(status().isForbidden());
        }
    }

    // ==================================================================
    // US-003 — the workflow is enforced
    // ==================================================================

    @Nested
    @DisplayName("US-003 status transitions")
    class StatusTransitions {

        @Test
        @DisplayName("walks a ticket through the full lifecycle, recording every step (TASK-012)")
        void fullLifecycle() throws Exception {
            Long ticketId = createTicketAsCustomer();
            claimTicket(ticketId, agentToken, agentId);

            transition(ticketId, TicketStatus.IN_PROGRESS, "Reproduced the issue");
            transition(ticketId, TicketStatus.RESOLVED, "Fix deployed");
            transition(ticketId, TicketStatus.CLOSED, "Confirmed by customer");

            mockMvc.perform(get("/api/v1/tickets/{id}", ticketId)
                            .header("Authorization", "Bearer " + agentToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("CLOSED"))
                    // creation + three transitions
                    .andExpect(jsonPath("$.statusHistory.length()").value(4))
                    .andExpect(jsonPath("$.statusHistory[3].oldStatus").value("RESOLVED"))
                    .andExpect(jsonPath("$.statusHistory[3].newStatus").value("CLOSED"))
                    .andExpect(jsonPath("$.statusHistory[3].note").value("Confirmed by customer"))
                    .andExpect(jsonPath("$.statusHistory[3].changedBy.email").value("agent@test.com"))
                    // CLOSED is terminal, so nothing is offered
                    .andExpect(jsonPath("$.allowedTransitions.length()").value(0));
        }

        @Test
        @DisplayName("returns 409 for OPEN -> RESOLVED and says what is allowed instead (TASK-011)")
        void rejectsIllegalTransition() throws Exception {
            Long ticketId = createTicketAsCustomer();
            claimTicket(ticketId, agentToken, agentId);

            mockMvc.perform(patch("/api/v1/tickets/{id}/status", ticketId)
                            .header("Authorization", "Bearer " + agentToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(new UpdateStatusRequest(TicketStatus.RESOLVED, null))))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.error").value("Invalid Status Transition"))
                    .andExpect(jsonPath("$.details.currentStatus").value("OPEN"))
                    .andExpect(jsonPath("$.details.requestedStatus").value("RESOLVED"))
                    .andExpect(jsonPath("$.details.allowedTransitions").isArray());
        }

        @Test
        @DisplayName("a CLOSED ticket cannot be reopened")
        void closedIsTerminal() throws Exception {
            Long ticketId = createTicketAsCustomer();
            claimTicket(ticketId, agentToken, agentId);
            transition(ticketId, TicketStatus.CLOSED, "Duplicate");

            mockMvc.perform(patch("/api/v1/tickets/{id}/status", ticketId)
                            .header("Authorization", "Bearer " + agentToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(new UpdateStatusRequest(TicketStatus.OPEN, null))))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("a rejected transition leaves the stored status unchanged")
        void rejectedTransitionDoesNotMutate() throws Exception {
            Long ticketId = createTicketAsCustomer();
            claimTicket(ticketId, agentToken, agentId);

            mockMvc.perform(patch("/api/v1/tickets/{id}/status", ticketId)
                            .header("Authorization", "Bearer " + agentToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(new UpdateStatusRequest(TicketStatus.RESOLVED, null))))
                    .andExpect(status().isConflict());

            Ticket stored = ticketRepository.findById(ticketId).orElseThrow();
            assertThat(stored.getStatus()).isEqualTo(TicketStatus.OPEN);
        }
    }

    // ==================================================================
    // Data isolation
    // ==================================================================

    @Nested
    @DisplayName("visibility")
    class Visibility {

        @Test
        @DisplayName("a customer cannot read another customer's ticket")
        void customerCannotReadForeignTicket() throws Exception {
            Long ticketId = createTicketAsCustomer();

            User intruder = createUser("intruder@test.com", Role.CUSTOMER);
            String intruderToken = login(intruder.getEmail());

            mockMvc.perform(get("/api/v1/tickets/{id}", ticketId)
                            .header("Authorization", "Bearer " + intruderToken))
                    .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("the list endpoint shows a customer only their own tickets")
        void listIsScopedToTheCaller() throws Exception {
            createTicketAsCustomer();

            User intruder = createUser("intruder2@test.com", Role.CUSTOMER);
            String intruderToken = login(intruder.getEmail());

            mockMvc.perform(get("/api/v1/tickets")
                            .header("Authorization", "Bearer " + intruderToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content.length()").value(0));
        }

        @Test
        @DisplayName("an admin sees every ticket")
        void adminSeesEverything() throws Exception {
            createTicketAsCustomer();

            mockMvc.perform(get("/api/v1/tickets")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content.length()").value(1));
        }
    }

    // ==================================================================
    // Authentication
    // ==================================================================

    @Nested
    @DisplayName("authentication")
    class Authentication {

        @Test
        @DisplayName("registration returns 201 and a usable token")
        void registerReturnsToken() throws Exception {
            mockMvc.perform(post("/api/v1/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(new RegisterRequest(
                                    "New Person", "new@test.com", PASSWORD, Role.CUSTOMER))))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.token").isNotEmpty())
                    .andExpect(jsonPath("$.tokenType").value("Bearer"))
                    // The password hash must never appear in a response.
                    .andExpect(jsonPath("$.user.password").doesNotExist());
        }

        @Test
        @DisplayName("a duplicate email is rejected with 409")
        void rejectsDuplicateEmail() throws Exception {
            mockMvc.perform(post("/api/v1/auth/register")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(new RegisterRequest(
                                    "Copy Cat", "customer@test.com", PASSWORD, Role.CUSTOMER))))
                    .andExpect(status().isConflict());
        }

        @Test
        @DisplayName("a wrong password gives 401 without revealing whether the account exists")
        void rejectsWrongPassword() throws Exception {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(new LoginRequest("customer@test.com", "WrongPassword1!"))))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Invalid email or password"));
        }

        @Test
        @DisplayName("an unknown account gives the same 401 as a wrong password")
        void unknownAccountIsIndistinguishable() throws Exception {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json(new LoginRequest("nobody@test.com", PASSWORD))))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Invalid email or password"));
        }
    }

    // ==================================================================
    // Helpers
    // ==================================================================

    private User createUser(String email, Role role) {
        return userRepository.save(User.builder()
                .fullName("Test " + role)
                .email(email)
                .password(passwordEncoder.encode(PASSWORD))
                .role(role)
                .build());
    }

    private String login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new LoginRequest(email, PASSWORD))))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.get("token").asText();
    }

    private CreateTicketRequest validTicketRequest() {
        return new CreateTicketRequest(
                "Cannot reset my password",
                "The reset email never arrives, I have tried three times.",
                TicketCategory.ACCOUNT,
                TicketPriority.HIGH);
    }

    private Long createTicketAsCustomer() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/tickets")
                        .header("Authorization", "Bearer " + customerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(validTicketRequest())))
                .andExpect(status().isCreated())
                .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private void claimTicket(Long ticketId, String token, Long agent) throws Exception {
        mockMvc.perform(patch("/api/v1/tickets/{id}/assignee", ticketId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new AssignTicketRequest(agent))))
                .andExpect(status().isOk());
    }

    private void transition(Long ticketId, TicketStatus target, String note) throws Exception {
        mockMvc.perform(patch("/api/v1/tickets/{id}/status", ticketId)
                        .header("Authorization", "Bearer " + agentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(new UpdateStatusRequest(target, note))))
                .andExpect(status().isOk());
    }

    /** Serialises a DTO to a JSON string for a request body. */
    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }
}
