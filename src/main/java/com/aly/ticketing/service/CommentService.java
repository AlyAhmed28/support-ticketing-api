package com.aly.ticketing.service;

import com.aly.ticketing.domain.entity.Comment;
import com.aly.ticketing.domain.entity.Ticket;
import com.aly.ticketing.domain.entity.User;
import com.aly.ticketing.dto.request.CreateCommentRequest;
import com.aly.ticketing.dto.response.CommentResponse;
import com.aly.ticketing.exception.ResourceNotFoundException;
import com.aly.ticketing.repository.CommentRepository;
import com.aly.ticketing.repository.TicketRepository;
import com.aly.ticketing.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Comments on tickets (TASK-008).
 *
 * <p>Kept separate from {@code TicketService} so that each class has one reason to change:
 * the ticket workflow and the discussion thread are independent concerns, and
 * {@code TicketService} is already the busiest class in the application.
 */
@Service
@RequiredArgsConstructor
public class CommentService {

    private final CommentRepository commentRepository;
    private final TicketRepository ticketRepository;
    private final UserRepository userRepository;
    private final TicketAccessPolicy accessPolicy;

    @Transactional
    public CommentResponse addComment(Long ticketId, CreateCommentRequest request, Long callerId) {

        Ticket ticket = loadTicket(ticketId);
        User caller = loadUser(callerId);

        accessPolicy.ensureCanComment(caller, ticket);

        Comment comment = Comment.builder()
                .ticket(ticket)
                .author(caller)
                .body(request.body().trim())
                .build();

        return CommentResponse.from(commentRepository.save(comment));
    }

    /**
     * The thread for one ticket.
     *
     * <p>{@code readOnly = true} lets Hibernate skip dirty-checking on everything loaded in
     * this transaction, and allows the driver to route the statement to a read replica in a
     * deployment that has one.
     */
    @Transactional(readOnly = true)
    public List<CommentResponse> getComments(Long ticketId, Long callerId) {

        Ticket ticket = loadTicket(ticketId);
        User caller = loadUser(callerId);

        // Visibility of the thread follows visibility of the ticket.
        accessPolicy.ensureCanView(caller, ticket);

        return commentRepository.findByTicketIdOrderByCreatedAtAsc(ticketId)
                .stream()
                .map(CommentResponse::from)
                .toList();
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
