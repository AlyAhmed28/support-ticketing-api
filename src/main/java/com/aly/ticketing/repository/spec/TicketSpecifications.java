package com.aly.ticketing.repository.spec;

import com.aly.ticketing.domain.entity.Ticket;
import com.aly.ticketing.domain.enums.TicketCategory;
import com.aly.ticketing.domain.enums.TicketPriority;
import com.aly.ticketing.domain.enums.TicketStatus;
import org.springframework.data.jpa.domain.Specification;

/**
 * Reusable, composable query fragments for {@link Ticket}.
 *
 * <p>A {@link Specification} is a small object that knows how to add one {@code WHERE}
 * predicate to a query. They combine with {@code and(...)}/{@code or(...)}, which lets the
 * service build exactly the query the request asked for:
 *
 * <pre>{@code
 * Specification.allOf(createdBy(userId), hasStatus(OPEN))
 * }</pre>
 *
 * <p>Every method returns {@code null} when its argument is absent. Spring Data treats a
 * {@code null} specification as "no restriction", so optional filters need no {@code if}
 * statements at the call site.
 */
public final class TicketSpecifications {

    /** Utility class: never instantiated. */
    private TicketSpecifications() {
    }

    /** Restricts to tickets raised by a given customer. */
    public static Specification<Ticket> createdBy(Long userId) {
        if (userId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("createdBy").get("id"), userId);
    }

    /** Restricts to tickets currently assigned to a given agent. */
    public static Specification<Ticket> assignedTo(Long userId) {
        if (userId == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("assignedTo").get("id"), userId);
    }

    /** Restricts to tickets nobody has picked up yet. */
    public static Specification<Ticket> unassigned() {
        return (root, query, cb) -> cb.isNull(root.get("assignedTo"));
    }

    public static Specification<Ticket> hasStatus(TicketStatus status) {
        if (status == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<Ticket> hasCategory(TicketCategory category) {
        if (category == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("category"), category);
    }

    public static Specification<Ticket> hasPriority(TicketPriority priority) {
        if (priority == null) {
            return null;
        }
        return (root, query, cb) -> cb.equal(root.get("priority"), priority);
    }

    /**
     * Case-insensitive partial match on the title.
     *
     * <p>{@code cb.lower(...)} is applied to the column so the comparison does not depend on
     * the database's collation settings.
     */
    public static Specification<Ticket> titleContains(String term) {
        if (term == null || term.isBlank()) {
            return null;
        }
        String pattern = "%" + term.trim().toLowerCase() + "%";
        return (root, query, cb) -> cb.like(cb.lower(root.get("title")), pattern);
    }
}
