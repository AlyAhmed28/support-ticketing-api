package com.aly.ticketing.exception;

/**
 * Thrown when an entity referenced by id does not exist. Mapped to HTTP 404.
 *
 * <p>Extends {@link RuntimeException} (unchecked) rather than {@link Exception}. A checked
 * exception would force every layer between the repository and the controller to declare or
 * catch it, even though none of them can do anything useful about it — the only sensible
 * handler is the global one.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }

    /** Convenience factory producing a consistent message, e.g. {@code "Ticket not found with id 42"}. */
    public static ResourceNotFoundException of(String resource, Object id) {
        return new ResourceNotFoundException("%s not found with id %s".formatted(resource, id));
    }
}
