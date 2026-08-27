package com.aly.ticketing.dto.response;

import com.aly.ticketing.domain.entity.User;
import com.aly.ticketing.domain.enums.Role;

/**
 * The safe, public projection of a {@link User}.
 *
 * <p>Serialising the entity directly would expose the BCrypt password hash to every client
 * that reads a ticket. This record exposes four fields and cannot leak a fifth.
 */
public record UserSummaryResponse(
        Long id,
        String fullName,
        String email,
        Role role
) {

    /** Null-tolerant factory: a ticket with no assignee maps to a null assignee in the response. */
    public static UserSummaryResponse from(User user) {
        if (user == null) {
            return null;
        }
        return new UserSummaryResponse(user.getId(), user.getFullName(), user.getEmail(), user.getRole());
    }
}
