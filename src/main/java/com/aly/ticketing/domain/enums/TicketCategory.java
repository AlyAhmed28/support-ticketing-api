package com.aly.ticketing.domain.enums;

/**
 * The functional area a ticket belongs to (TASK-003).
 *
 * <p>Modelled as an enum rather than a free-text column .
 */
public enum TicketCategory {

    /** Product faults, errors, outages. */
    TECHNICAL,

    /** Invoices, payments, refunds. */
    BILLING,

    /** Login problems, profile and permission changes. */
    ACCOUNT,

    /** Anything that does not fit the categories above. */
    GENERAL
}
