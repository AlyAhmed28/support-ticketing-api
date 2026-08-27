package com.aly.ticketing.domain.entity;

import com.aly.ticketing.domain.enums.TicketStatus;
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
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/**
 * An immutable audit record of one status change (TASK-012).
 *
 * <p>The {@code tickets} table only ever holds the <em>current</em> status; every prior value
 * would be lost on update. This table is the append-only log that answers "who moved this
 * ticket to CLOSED, and when?" — the question every support organisation eventually asks.
 *
 * <p>There is deliberately no setter-driven update path and no delete: rows are written once
 * by {@code TicketService} and never modified.
 */
@Entity
@Table(
        name = "ticket_status_history",
        indexes = @Index(name = "idx_history_ticket", columnList = "ticket_id")
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TicketStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id", nullable = false)
    private Ticket ticket;

    /**
     * Null for the very first entry, which records the ticket's creation: there is no
     * previous status to report at that point.
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "old_status", length = 20)
    private TicketStatus oldStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 20)
    private TicketStatus newStatus;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "changed_by_id", nullable = false)
    private User changedBy;

    /** Optional free-text reason supplied by the agent making the change. */
    @Column(length = 500)
    private String note;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant changedAt;
}
