package com.aly.ticketing.domain.enums;

/**
 * Roles recognised by the system.
 *
 * <p>Spring Security expects authorities to be prefixed with {@code ROLE_} when the
 * {@code hasRole(...)} style checks are used, so the prefix is produced here once, in
 * {@link #asAuthority()}, rather than being repeated as a string literal across the codebase.
 */
public enum Role {

    /** End user who opens tickets and can only see their own. */
    CUSTOMER,

    /** Support agent who works the tickets assigned to them. */
    AGENT,

    /** Administrator: full visibility, and the only role that can assign work to others. */
    ADMIN;

    public String asAuthority() {
        return "ROLE_" + name();
    }
}
