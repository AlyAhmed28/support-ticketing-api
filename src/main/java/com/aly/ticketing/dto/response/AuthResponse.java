package com.aly.ticketing.dto.response;

/**
 * Returned by register and login.
 *
 * <p>{@code tokenType} is included so a client knows to send
 * {@code Authorization: Bearer <token>} without having to hard-code the scheme.
 */
public record AuthResponse(
        String token,
        String tokenType,
        long expiresInSeconds,
        UserSummaryResponse user
) {

    public static AuthResponse of(String token, long expiresInSeconds, UserSummaryResponse user) {
        return new AuthResponse(token, "Bearer", expiresInSeconds, user);
    }
}
