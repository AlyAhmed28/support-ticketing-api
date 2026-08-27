package com.aly.ticketing.domain.enums;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the status workflow (TASK-010, TASK-011).
 *
 * <p>These are pure unit tests: no Spring context, no database, no mocks. They run in
 * milliseconds, which is exactly what you want for the rule that is most likely to change and
 * most costly to get wrong. Pushing the workflow into an enum instead of into the service is
 * what makes testing it this cheap.
 */
@DisplayName("TicketStatus workflow")
class TicketStatusTest {

    @Nested
    @DisplayName("permitted transitions")
    class PermittedTransitions {

        /**
         * {@code @ParameterizedTest} runs the same method once per row. It replaces eight nearly
         * identical test methods, and a new rule is a new line rather than a new copy-paste.
         */
        @ParameterizedTest(name = "{0} -> {1} is allowed")
        @CsvSource({
                "OPEN,        IN_PROGRESS",
                "OPEN,        CLOSED",
                "IN_PROGRESS, RESOLVED",
                "IN_PROGRESS, OPEN",
                "IN_PROGRESS, CLOSED",
                "RESOLVED,    CLOSED",
                "RESOLVED,    IN_PROGRESS"
        })
        void allowsValidTransition(TicketStatus from, TicketStatus to) {
            assertThat(from.canTransitionTo(to)).isTrue();
        }
    }

    @Nested
    @DisplayName("rejected transitions")
    class RejectedTransitions {

        @ParameterizedTest(name = "{0} -> {1} is rejected")
        @CsvSource({
                // Work cannot be resolved before it has been started.
                "OPEN,     RESOLVED",
                // A closed ticket is terminal; nothing may follow it.
                "CLOSED,   OPEN",
                "CLOSED,   IN_PROGRESS",
                "CLOSED,   RESOLVED",
                // Resolution cannot jump backwards past IN_PROGRESS.
                "RESOLVED, OPEN"
        })
        void rejectsInvalidTransition(TicketStatus from, TicketStatus to) {
            assertThat(from.canTransitionTo(to)).isFalse();
        }

        /**
         * A "transition" to the same status is not a state change. Accepting it would write a
         * meaningless OPEN-to-OPEN row into the audit trail.
         */
        @ParameterizedTest(name = "{0} -> {0} is rejected")
        @EnumSource(TicketStatus.class)
        void rejectsSelfTransition(TicketStatus status) {
            assertThat(status.canTransitionTo(status)).isFalse();
        }

        @ParameterizedTest
        @EnumSource(TicketStatus.class)
        void rejectsNullTarget(TicketStatus status) {
            assertThat(status.canTransitionTo(null)).isFalse();
        }
    }

    @Nested
    @DisplayName("terminal states")
    class TerminalStates {

        @Test
        void closedIsTerminal() {
            assertThat(TicketStatus.CLOSED.isTerminal()).isTrue();
            assertThat(TicketStatus.CLOSED.allowedTransitions()).isEmpty();
        }

        @ParameterizedTest
        @EnumSource(value = TicketStatus.class, names = "CLOSED", mode = EnumSource.Mode.EXCLUDE)
        void everyOtherStatusHasSomewhereToGo(TicketStatus status) {
            assertThat(status.isTerminal()).isFalse();
            assertThat(status.allowedTransitions()).isNotEmpty();
        }
    }

    @Nested
    @DisplayName("structural guarantees")
    class StructuralGuarantees {

        /**
         * Guards against a future edit adding a status constant but forgetting to add its row to
         * the transition table — which would otherwise surface as a NullPointerException at
         * runtime, on a customer's request, rather than here.
         */
        @ParameterizedTest
        @EnumSource(TicketStatus.class)
        void everyStatusHasAnEntryInTheTable(TicketStatus status) {
            assertThat(status.allowedTransitions()).isNotNull();
        }

        /** The exposed set must not be modifiable by a caller, or the rules could be edited at runtime. */
        @Test
        void allowedTransitionsAreImmutable() {
            var transitions = TicketStatus.OPEN.allowedTransitions();
            assertThat(transitions).isNotEmpty();
            org.junit.jupiter.api.Assertions.assertThrows(
                    UnsupportedOperationException.class,
                    () -> transitions.add(TicketStatus.RESOLVED));
        }

        /** Every reachable ticket must be able to reach CLOSED, or tickets could never be finished. */
        @ParameterizedTest
        @EnumSource(value = TicketStatus.class, names = "CLOSED", mode = EnumSource.Mode.EXCLUDE)
        void everyStatusCanEventuallyBeClosed(TicketStatus status) {
            assertThat(status.canTransitionTo(TicketStatus.CLOSED)).isTrue();
        }
    }
}
