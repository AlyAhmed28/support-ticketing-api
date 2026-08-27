package com.aly.ticketing.exception;

/**
 * Thrown when the caller is authenticated but not permitted to perform the operation
 * (TASK-009). Mapped to HTTP 403.
 *
 * <p>The distinction matters: 401 means "I do not know who you are", 403 means "I know
 * exactly who you are, and you may not do this".
 */
public class ForbiddenOperationException extends RuntimeException {

    public ForbiddenOperationException(String message) {
        super(message);
    }
}
