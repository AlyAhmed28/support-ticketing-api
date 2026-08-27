package com.aly.ticketing.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Reads the {@code Authorization: Bearer <token>} header and, when the token is valid,
 * populates the {@code SecurityContext} for the remainder of the request.
 *
 * <p>This is the Spring equivalent of an Express middleware such as:
 * <pre>{@code
 * function auth(req, res, next) {
 *   const token = req.headers.authorization?.split(' ')[1];
 *   req.user = jwt.verify(token, SECRET);
 *   next();
 * }
 * }</pre>
 * with two differences worth knowing:
 * <ul>
 *   <li>It extends {@link OncePerRequestFilter}, which guarantees the logic runs exactly once
 *       even when the request is forwarded internally (an error dispatch, for instance).
 *       A plain {@code Filter} can run twice in those cases.</li>
 *   <li>On an invalid or absent token it does <strong>not</strong> reject the request. It
 *       simply leaves the context empty and calls {@code filterChain.doFilter(...)}. Deciding
 *       whether anonymous access is acceptable belongs to the authorization rules in
 *       {@link SecurityConfig}, not here — that separation is what lets {@code /auth/login}
 *       and the protected endpoints share one filter.</li>
 * </ul>
 */
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    // Deliberately NOT annotated @Component. Spring Boot auto-registers any Filter bean it
    // finds into the plain servlet filter chain, which would run this filter a second time
    // for every request, including ones Spring Security is configured to ignore. It is
    // instantiated explicitly in SecurityConfig instead, so it exists only inside the
    // security filter chain.

    private static final String AUTH_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final AppUserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {

        String token = extractBearerToken(request);

        // No token, or a context already populated by an earlier filter: nothing to do.
        if (token != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            jwtService.extractSubjectIfValid(token)
                    .ifPresent(email -> authenticate(email, request));
        }

        filterChain.doFilter(request, response);
    }

    /** Returns the raw token, or {@code null} when the header is missing or not a Bearer header. */
    private String extractBearerToken(HttpServletRequest request) {
        String header = request.getHeader(AUTH_HEADER);
        if (header == null || !header.startsWith(BEARER_PREFIX)) {
            return null;
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }

    /**
     * Loads the user named in the token and marks the request as authenticated.
     *
     * <p>The three-argument {@code UsernamePasswordAuthenticationToken} constructor is the
     * "already authenticated" one — it sets {@code authenticated = true}. The two-argument
     * constructor produces an unauthenticated token intended as input to an
     * {@code AuthenticationManager}. Using the wrong one here is a common and subtle bug.
     *
     * <p>Credentials are passed as {@code null}: the password is irrelevant once the signature
     * has been verified, and holding it in memory would serve no purpose.
     */
    private void authenticate(String email, HttpServletRequest request) {
        try {
            UserDetails userDetails = userDetailsService.loadUserByUsername(email);

            UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                    userDetails,
                    null,
                    userDetails.getAuthorities());

            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);

        } catch (UsernameNotFoundException ex) {
            // The token is validly signed but names a user who has since been deleted.
            // Leaving the context empty causes the request to be rejected downstream as anonymous.
            logger.debug("Token references a user that no longer exists: " + email);
        }
    }
}
