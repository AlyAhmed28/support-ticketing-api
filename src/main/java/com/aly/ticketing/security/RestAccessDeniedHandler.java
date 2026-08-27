package com.aly.ticketing.security;

import com.aly.ticketing.dto.response.ApiErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Produces the 403 response when an authenticated caller lacks the required role.
 *
 * <p>Handles the case where the refusal happens inside the security filter chain, before any
 * controller runs — {@code GlobalExceptionHandler} cannot see those, because a filter sits
 * outside the dispatcher servlet that the {@code @RestControllerAdvice} wraps.
 */
@Component
@RequiredArgsConstructor
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    @Override
    public void handle(HttpServletRequest request,
                       HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {

        response.setStatus(HttpStatus.FORBIDDEN.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        ApiErrorResponse body = ApiErrorResponse.of(
                HttpStatus.FORBIDDEN.value(),
                "Forbidden",
                "Your role does not permit this operation.",
                request.getRequestURI());

        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
