package com.aly.ticketing.security;

import com.aly.ticketing.dto.response.ApiErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Produces the 401 response for unauthenticated requests to protected endpoints.
 *
 * <p>Without this bean, Spring Security's default entry point replies with an HTML login page
 * or a {@code WWW-Authenticate} challenge that makes a browser pop up a native dialog —
 * neither of which a JSON API client can use. Overriding it keeps every response in the API's
 * single error format.
 *
 * <p>{@link org.springframework.security.web.access.AccessDeniedHandler} is the sibling hook
 * for 403; both are wired in {@link SecurityConfig}.
 */
@Component
@RequiredArgsConstructor
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    @Override
    public void commence(HttpServletRequest request,
                         HttpServletResponse response,
                         AuthenticationException authException) throws IOException {

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);

        ApiErrorResponse body = ApiErrorResponse.of(
                HttpStatus.UNAUTHORIZED.value(),
                "Unauthorized",
                "Authentication is required. Send a valid 'Authorization: Bearer <token>' header.",
                request.getRequestURI());

        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
