package com.aly.ticketing.domain.enums;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * The lifecycle state of a ticket, together with the transitions that are legal from each
 * state (TASK-010).
 *
 * <p><strong>Why the rules live here.</strong> The alternative is a chain of {@code if}
 * statements inside the service layer. Keeping the transition table next to the states it
 * describes means:
 * <ul>
 *   <li>there is exactly one place to look, and to change, when the workflow changes;</li>
 *   <li>the rule cannot be bypassed by a future caller that forgets to run the check,
 *       because every caller must go through {@link #canTransitionTo(TicketStatus)};</li>
 *   <li>it is trivially unit-testable without a Spring context, a database, or mocks.</li>
 * </ul>
 *
 * <p><strong>The workflow.</strong>
 * <pre>
 *     OPEN ─────────────► IN_PROGRESS ─────────────► RESOLVED
 *       │                    │    ▲                     │
 *       │                    │    └─────────────────────┘   (customer says it is not fixed)
 *       │                    ▼
 *       └──────────────►  CLOSED  ◄────────────────────┘
 * </pre>
 * {@code CLOSED} is terminal: a closed ticket is an immutable record, and re-opening is
 * deliberately not allowed. If the problem recurs, a new ticket is raised, which keeps the
 * reporting on resolution times honest.
 */
public enum TicketStatus {

    /** Newly created, not yet picked up by an agent. */
    OPEN,

    /** An agent is actively working on it. */
    IN_PROGRESS,

    /** The agent believes it is fixed and is awaiting confirmation. */
    RESOLVED,

    /** Terminal state. No further transitions are permitted. */
    CLOSED;

    /**
     * The transition table. Declared as a {@code static final} field, which the JVM
     * initialises after all enum constants exist, so referencing the constants here is safe.
     *
     * <p>{@link EnumMap} and {@link EnumSet} are used instead of {@code HashMap}/{@code HashSet}
     * because they are backed by arrays and bit vectors respectively — the natural, allocation-free
     * choice when the keys are enum constants.
     */
    private static final Map<TicketStatus, Set<TicketStatus>> ALLOWED_TRANSITIONS;

    static {
        Map<TicketStatus, Set<TicketStatus>> transitions = new EnumMap<>(TicketStatus.class);
        transitions.put(OPEN,        Collections.unmodifiableSet(EnumSet.of(IN_PROGRESS, CLOSED)));
        transitions.put(IN_PROGRESS, Collections.unmodifiableSet(EnumSet.of(OPEN, RESOLVED, CLOSED)));
        transitions.put(RESOLVED,    Collections.unmodifiableSet(EnumSet.of(IN_PROGRESS, CLOSED)));
        transitions.put(CLOSED,      Collections.unmodifiableSet(EnumSet.noneOf(TicketStatus.class)));
        ALLOWED_TRANSITIONS = Collections.unmodifiableMap(transitions);
    }

    /**
     * Answers whether moving from this status to {@code target} is permitted (TASK-011).
     *
     * <p>A transition to the <em>same</em> status returns {@code false}: it is not a real
     * state change, and silently accepting it would write a misleading entry into the
     * status history.
     */
    public boolean canTransitionTo(TicketStatus target) {
        if (target == null) {
            return false;
        }
        return ALLOWED_TRANSITIONS.get(this).contains(target);
    }

    /**
     * The statuses reachable from this one. Exposed on the API so a client can render only
     * the buttons that will actually work, instead of guessing and handling a 409.
     */
    public Set<TicketStatus> allowedTransitions() {
        return ALLOWED_TRANSITIONS.get(this);
    }

    /** {@code true} when no transition out of this status exists. */
    public boolean isTerminal() {
        return ALLOWED_TRANSITIONS.get(this).isEmpty();
    }
}
