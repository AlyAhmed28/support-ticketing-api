package com.aly.ticketing.service;

import com.aly.ticketing.domain.entity.User;
import com.aly.ticketing.domain.enums.Role;
import com.aly.ticketing.dto.request.LoginRequest;
import com.aly.ticketing.dto.request.RegisterRequest;
import com.aly.ticketing.dto.response.AuthResponse;
import com.aly.ticketing.dto.response.UserSummaryResponse;
import com.aly.ticketing.exception.DuplicateResourceException;
import com.aly.ticketing.repository.UserRepository;
import com.aly.ticketing.security.AppUserPrincipal;
import com.aly.ticketing.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registration and login.
 *
 * <p>{@code @RequiredArgsConstructor} generates a constructor taking every {@code final} field,
 * and Spring injects the dependencies through it. Constructor injection rather than
 * {@code @Autowired} on fields is the recommended style because the fields can be {@code final}
 * (so the object is immutable and thread-safe), the class can be instantiated in a plain unit
 * test with {@code new AuthService(mockRepo, ...)}, and a missing dependency is a startup
 * failure instead of a {@code NullPointerException} at request time.
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    /**
     * Creates an account and returns a token, so the caller is logged in immediately.
     *
     * <p>{@code @Transactional} wraps the method in a database transaction. Every write inside
     * it either commits together or rolls back together; by default Spring rolls back on any
     * unchecked exception.
     */
    @Transactional
    public AuthResponse register(RegisterRequest request) {

        String email = normaliseEmail(request.email());

        // Checked first so the caller gets a clear 409 rather than a database constraint error...
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("An account with email %s already exists".formatted(email));
        }

        User user = User.builder()
                .fullName(request.fullName().trim())
                .email(email)
                // Never store the plain password. BCrypt generates a random salt per hash.
                .password(passwordEncoder.encode(request.password()))
                .role(request.role() == null ? Role.CUSTOMER : request.role())
                .build();

        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            // ...and caught here as well, because the check above is not atomic: two concurrent
            // registrations can both pass it. The unique index on the column is the real
            // guarantee; this converts its error into the same 409 the caller would otherwise
            // have received.
            throw new DuplicateResourceException("An account with email %s already exists".formatted(email));
        }

        return buildAuthResponse(user);
    }

    /**
     * Verifies credentials and issues a token.
     *
     * <p>The password comparison is delegated to {@link AuthenticationManager} rather than
     * written here. That keeps a single code path for authentication, and it means the
     * comparison uses BCrypt's constant-time check, which does not leak information through
     * how long it takes to fail.
     */
    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {

        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        normaliseEmail(request.email()),
                        request.password()));

        // A failure above throws AuthenticationException, which GlobalExceptionHandler turns
        // into a generic 401 — deliberately not revealing whether the email exists.
        AppUserPrincipal principal = (AppUserPrincipal) authentication.getPrincipal();

        return buildAuthResponse(principal.getUser());
    }

    private AuthResponse buildAuthResponse(User user) {
        String token = jwtService.generateToken(new AppUserPrincipal(user));
        return AuthResponse.of(token, jwtService.getExpirationSeconds(), UserSummaryResponse.from(user));
    }

    /**
     * Email addresses are case-insensitive in practice, so they are stored and compared in
     * lower case. Without this, {@code Aly@example.com} and {@code aly@example.com} become two
     * accounts and the unique index does not stop it.
     */
    private String normaliseEmail(String email) {
        return email.trim().toLowerCase();
    }
}
