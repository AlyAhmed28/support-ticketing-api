package com.aly.ticketing.domain.entity;

import com.aly.ticketing.domain.enums.TicketCategory;
import com.aly.ticketing.domain.enums.TicketPriority;
import com.aly.ticketing.domain.enums.TicketStatus;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * The core aggregate of the system (TASK-001).
 *
 * A ticket owns its comments and its status history: those rows have no meaning without
 * the ticket, which is why both associations cascade and are orphan-removing.
 */
@Entity
@Table(
        name = "tickets",
        indexes = {
                // The two columns every list query filters on. Without these, showing an
                // agent their queue degrades into a full table scan as the table grows.
                @Index(name = "idx_ticket_created_by", columnList = "created_by_id"),
                @Index(name = "idx_ticket_assigned_to", columnList = "assigned_to_id"),
                @Index(name = "idx_ticket_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Ticket {

    // Set Id in the Database as Primary Key 
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Add constrains on the title column in database as it's length less than 150 and not NULL
    @Column(nullable = false, length = 150)
    private String title;

    // make Sure that description field is long text
    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    // Store values of enum as words not digits so we use EnumType.STRING
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TicketCategory category;

    // Store values of enum as words not digits so we use EnumType.STRING
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TicketPriority priority;

    // Store values of enum as words not digits so we use EnumType.STRING
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TicketStatus status;

    /**
     * The customer who raised the ticket.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_id", nullable = false)
    private User createdBy;

    /** The agent currently responsible. Null until someone is assigned. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to_id")
    private User assignedTo;

    @OneToMany(mappedBy = "ticket", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("createdAt ASC")
    @Builder.Default
    private List<Comment> comments = new ArrayList<>();

    @OneToMany(mappedBy = "ticket", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("changedAt ASC")
    @Builder.Default
    private List<TicketStatusHistory> statusHistory = new ArrayList<>();

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    // ---------------------------------------------------------------------
    // Helper methods that keep both sides of the bidirectional associations in
    // sync. Setting only one side leaves the in-memory object graph inconsistent
    // with what is about to be written to the database.
    // ---------------------------------------------------------------------

    public void addComment(Comment comment) {
        comments.add(comment);
        comment.setTicket(this);
    }

    public void addStatusHistoryEntry(TicketStatusHistory entry) {
        statusHistory.add(entry);
        entry.setTicket(this);
    }

    public boolean isAssigned() {
        return assignedTo != null;
    }
}
