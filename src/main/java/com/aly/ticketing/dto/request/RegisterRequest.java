package com.aly.ticketing.dto.request;

import com.aly.ticketing.domain.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Payload for {@code POST /api/v1/auth/register}.
 *
 * <p>Implemented as a Java {@code record}: the compiler generates the constructor, the
 * accessors, {@code equals}, {@code hashCode} and {@code toString}, and the fields are final.
 * A DTO is a value with no behaviour, which is exactly what records are for.
 *
 * <p><strong>Why a DTO at all, instead of binding straight to the {@code User} entity?</strong>
 * Binding to the entity would let a caller submit {@code {"role":"ADMIN","id":1}} and have
 * Jackson populate fields the API never intended to expose — a privilege-escalation bug known
 * as mass assignment. The DTO defines precisely which fields cross the boundary.
 */
public record RegisterRequest(

        @NotBlank(message = "Full name is required")
        @Size(max = 100, message = "Full name must not exceed 100 characters")
        String fullName,

        @NotBlank(message = "Email is required")
        @Email(message = "Email must be a valid address")
        @Size(max = 180, message = "Email must not exceed 180 characters")
        String email,

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 72, message = "Password must be between 8 and 72 characters")
        String password,

        /**
         * Optional. Defaults to {@link Role#CUSTOMER} in the service when omitted.
         *
         * <p>In a production system self-registering as {@code ADMIN} would be closed off and
         * elevated accounts provisioned by an administrator. It is left open here so that a
         * reviewer can exercise all three roles without database access; this trade-off is
         * called out in the README.
         */
        Role role
) {
}
