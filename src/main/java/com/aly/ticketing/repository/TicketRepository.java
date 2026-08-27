package com.aly.ticketing.repository;

import com.aly.ticketing.domain.entity.Ticket;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for {@link Ticket}.
 *
 * <p>It extends {@link JpaSpecificationExecutor} so that list queries can be composed at
 * runtime from whichever filters the caller supplied. The alternative — a method per filter
 * combination ({@code findByStatus}, {@code findByStatusAndPriority}, ...) — grows
 * combinatorially and is unmaintainable.
 */
@Repository
public interface TicketRepository extends JpaRepository<Ticket, Long>, JpaSpecificationExecutor<Ticket> {

    /**
     * Loads a ticket together with both user associations in a single query.
     *
     * <p>The comment and history collections are intentionally <em>not</em> included. Fetching
     * two {@code List} collections in one query makes Hibernate throw
     * {@code MultipleBagFetchException}, and even where it succeeds it produces a cartesian
     * product. They are loaded by their own repositories instead.
     */
    @EntityGraph(attributePaths = {"createdBy", "assignedTo"})
    Optional<Ticket> findWithUsersById(Long id);

    /**
     * Page of tickets matching the given specification, with both user associations joined in.
     *
     * <p>Redeclaring the inherited {@code findAll(Specification, Pageable)} here is what lets
     * us attach {@code @EntityGraph} to it.
     */
    @Override
    @EntityGraph(attributePaths = {"createdBy", "assignedTo"})
    Page<Ticket> findAll(Specification<Ticket> specification, Pageable pageable);
}
