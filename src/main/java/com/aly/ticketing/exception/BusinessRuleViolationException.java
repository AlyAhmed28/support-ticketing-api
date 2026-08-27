package com.aly.ticketing.exception;

/**
 * Thrown when a request is well-formed but breaks a domain rule that is not covered by a
 * more specific exception — for example assigning a ticket to a user who is not an agent.
 * Mapped to HTTP 422 Unprocessable Entity.
 */
public class BusinessRuleViolationException extends RuntimeException {

    public BusinessRuleViolationException(String message) {
        super(message);
    }
}
