package com.aly.ticketing.repository;

import com.aly.ticketing.domain.entity.Comment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {

    /**
     * Comments on a ticket, oldest first.
     *
     * <p>{@code @EntityGraph} tells Hibernate to fetch each comment's author in the same
     * SQL statement via a join. Without it, rendering twenty comments issues one query for
     * the comments plus twenty more for the authors — the N+1 problem.
     */
    @EntityGraph(attributePaths = "author")
    List<Comment> findByTicketIdOrderByCreatedAtAsc(Long ticketId);
}
