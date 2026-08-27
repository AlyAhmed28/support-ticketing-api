package com.aly.ticketing.exception;

/** Thrown when a uniqueness rule is violated, e.g. registering an email already in use. Mapped to HTTP 409. */
public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String message) {
        super(message);
    }
}
