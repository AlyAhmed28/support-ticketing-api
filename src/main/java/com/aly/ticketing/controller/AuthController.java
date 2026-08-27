package com.aly.ticketing.controller;

import com.aly.ticketing.dto.request.LoginRequest;
import com.aly.ticketing.dto.request.RegisterRequest;
import com.aly.ticketing.dto.response.AuthResponse;
import com.aly.ticketing.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Obtaining a token.
 *
 * <p>{@code @RestController} is {@code @Controller} plus {@code @ResponseBody}: every return
 * value is serialised to the response body (as JSON here) rather than resolved as a view name.
 *
 * <p>The URL is versioned — {@code /api/v1/...} — so that a future breaking change can be
 * introduced as {@code /api/v2} while existing clients keep working.
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Register and obtain a JWT")
public class AuthController {

    private final AuthService authService;

    /**
     * {@code @Valid} is what actually triggers Bean Validation on the request body. Without it
     * the constraints on {@link RegisterRequest} are inert annotations and every rule is
     * silently skipped — a mistake that is easy to make and hard to notice, because the
     * endpoint keeps working, just without validation.
     */
    @PostMapping("/register")
    @Operation(summary = "Create an account and receive a JWT")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Account created"),
            @ApiResponse(responseCode = "400", description = "Validation failed", content = @io.swagger.v3.oas.annotations.media.Content),
            @ApiResponse(responseCode = "409", description = "Email already registered", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        // 201 Created is the correct status for a request that brought a new resource into
        // existence; 200 would be a smaller, but real, inaccuracy in the contract.
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    @Operation(summary = "Exchange email and password for a JWT")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Authenticated"),
            @ApiResponse(responseCode = "401", description = "Invalid credentials", content = @io.swagger.v3.oas.annotations.media.Content)
    })
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }
}
