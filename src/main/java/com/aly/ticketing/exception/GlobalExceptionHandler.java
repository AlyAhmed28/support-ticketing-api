package com.aly.ticketing.exception;

import com.aly.ticketing.dto.response.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;

import java.util.List;
import java.util.Map;

/**
 * Translates exceptions into HTTP responses, in one place, for every controller.
 *
 * <p>{@code @RestControllerAdvice} registers this class as a cross-cutting handler: Spring
 * routes any exception escaping a controller to the {@code @ExceptionHandler} method whose
 * parameter type matches most closely. The effect is that controllers and services contain
 * no {@code try/catch} noise — they throw a meaningful exception and this class decides the
 * status code and body.
 *
 * <p>It is the direct equivalent of a terminal error-handling middleware in Express
 * ({@code app.use((err, req, res, next) => ...)}), but type-dispatched instead of relying on
 * inspecting {@code err.name}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 400 — request body failed Bean Validation ({@code @Valid} on a controller parameter). */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex,
                                                             HttpServletRequest request) {
        List<ApiErrorResponse.FieldValidationError> fieldErrors = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> new ApiErrorResponse.FieldValidationError(
                        error.getField(),
                        error.getDefaultMessage()))
                .toList();

        return ResponseEntity.badRequest().body(ApiErrorResponse.withFieldErrors(
                HttpStatus.BAD_REQUEST.value(),
                "Validation Failed",
                "One or more fields are invalid",
                request.getRequestURI(),
                fieldErrors));
    }

    /**
     * 400 — the body could not be parsed at all: malformed JSON, or an enum value outside the
     * permitted set (for example {@code "priority": "SUPER_URGENT"}).
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableBody(HttpMessageNotReadableException ex,
                                                                  HttpServletRequest request) {
        return ResponseEntity.badRequest().body(ApiErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                "Malformed Request",
                "Request body is missing or contains an invalid value. " +
                        "Check that enum fields use one of the documented values.",
                request.getRequestURI()));
    }

    /** 400 — a path variable or query parameter could not be converted, e.g. {@code /tickets/abc}. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex,
                                                                HttpServletRequest request) {
        String message = "Parameter '%s' has an invalid value: '%s'".formatted(ex.getName(), ex.getValue());
        return ResponseEntity.badRequest().body(ApiErrorResponse.of(
                HttpStatus.BAD_REQUEST.value(),
                "Invalid Parameter",
                message,
                request.getRequestURI()));
    }

    /** 401 — bad credentials at login, or an invalid/expired token. */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiErrorResponse> handleAuthentication(AuthenticationException ex,
                                                                  HttpServletRequest request) {
        // Deliberately generic: telling a caller whether the email exists is a user-enumeration leak.
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiErrorResponse.of(
                HttpStatus.UNAUTHORIZED.value(),
                "Unauthorized",
                "Invalid email or password",
                request.getRequestURI()));
    }

    /** 403 — authenticated, but not allowed (our own exception, TASK-009). */
    @ExceptionHandler(ForbiddenOperationException.class)
    public ResponseEntity<ApiErrorResponse> handleForbidden(ForbiddenOperationException ex,
                                                             HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiErrorResponse.of(
                HttpStatus.FORBIDDEN.value(),
                "Forbidden",
                ex.getMessage(),
                request.getRequestURI()));
    }

    /** 403 — thrown by Spring Security itself, e.g. a role check on the filter chain. */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(AccessDeniedException ex,
                                                                HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiErrorResponse.of(
                HttpStatus.FORBIDDEN.value(),
                "Forbidden",
                "You do not have permission to perform this action",
                request.getRequestURI()));
    }

    /** 404 — entity does not exist. */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(ResourceNotFoundException ex,
                                                            HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                "Not Found",
                ex.getMessage(),
                request.getRequestURI()));
    }

    /** 404 — no controller matched the URL at all. */
    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNoHandler(NoHandlerFoundException ex,
                                                             HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiErrorResponse.of(
                HttpStatus.NOT_FOUND.value(),
                "Not Found",
                "No endpoint %s %s".formatted(ex.getHttpMethod(), ex.getRequestURL()),
                request.getRequestURI()));
    }

    /**
     * 409 — the workflow forbids this transition (TASK-011).
     *
     * <p>The response includes the transitions that <em>are</em> available, which turns a
     * dead-end error into something a client can act on.
     */
    @ExceptionHandler(InvalidStatusTransitionException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidTransition(InvalidStatusTransitionException ex,
                                                                     HttpServletRequest request) {
        Map<String, Object> details = Map.of(
                "currentStatus", ex.getCurrentStatus(),
                "requestedStatus", ex.getRequestedStatus(),
                "allowedTransitions", ex.getAllowedTransitions());

        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiErrorResponse.withDetails(
                HttpStatus.CONFLICT.value(),
                "Invalid Status Transition",
                ex.getMessage(),
                request.getRequestURI(),
                details));
    }

    /** 409 — uniqueness violation. */
    @ExceptionHandler(DuplicateResourceException.class)
    public ResponseEntity<ApiErrorResponse> handleDuplicate(DuplicateResourceException ex,
                                                             HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ApiErrorResponse.of(
                HttpStatus.CONFLICT.value(),
                "Conflict",
                ex.getMessage(),
                request.getRequestURI()));
    }

    /** 422 — well-formed request that breaks a domain rule. */
    @ExceptionHandler(BusinessRuleViolationException.class)
    public ResponseEntity<ApiErrorResponse> handleBusinessRule(BusinessRuleViolationException ex,
                                                                HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(ApiErrorResponse.of(
                HttpStatus.UNPROCESSABLE_ENTITY.value(),
                "Unprocessable Entity",
                ex.getMessage(),
                request.getRequestURI()));
    }

    /**
     * 500 — the catch-all.
     *
     * <p>The exception is logged in full server-side, but the client receives a generic
     * message. Echoing a stack trace back over HTTP leaks class names, library versions and
     * sometimes SQL, all of which are useful to an attacker.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception on {} {}", request.getMethod(), request.getRequestURI(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(ApiErrorResponse.of(
                HttpStatus.INTERNAL_SERVER_ERROR.value(),
                "Internal Server Error",
                "An unexpected error occurred. Please contact support if the problem persists.",
                request.getRequestURI()));
    }
}
