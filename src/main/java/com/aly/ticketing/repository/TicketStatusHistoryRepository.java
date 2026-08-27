package com.aly.ticketing.repository;

import com.aly.ticketing.domain.entity.TicketStatusHistory;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TicketStatusHistoryRepository extends JpaRepository<TicketStatusHistory, Long> {

    /** The audit trail for one ticket, in chronological order (TASK-012). */
    @EntityGraph(attributePaths = "changedBy")
    List<TicketStatusHistory> findByTicketIdOrderByChangedAtAsc(Long ticketId);
}
