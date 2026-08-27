package com.aly.ticketing.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * The security configuration for the whole API.
 *
 * <p>Spring Security works as a chain of servlet filters placed in front of the application.
 * Every request passes through it before any controller is reached, which is what makes it
 * impossible to forget to protect a new endpoint: the default here is "deny", and access must
 * be granted explicitly.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity   // enables @PreAuthorize on service and controller methods
@RequiredArgsConstructor
public class SecurityConfig {

    private final AppUserDetailsService userDetailsService;
    private final JwtService jwtService;
    private final RestAuthenticationEntryPoint authenticationEntryPoint;
    private final RestAccessDeniedHandler accessDeniedHandler;

    /**
     * BCrypt is the password hashing algorithm.
     *
     * <p>It is deliberately slow and salts each hash automatically, so two users with the same
     * password get different stored values and a stolen database cannot be attacked with a
     * precomputed rainbow table. A general-purpose hash such as SHA-256 is the wrong tool here
     * precisely because it is fast.
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * The provider that performs username/password authentication at login: it calls
     * {@link AppUserDetailsService}, then verifies the submitted password against the stored
     * hash using the encoder above.
     */
    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    /** Exposes the {@link AuthenticationManager} so {@code AuthService} can trigger a login. */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration)
            throws Exception {
        return configuration.getAuthenticationManager();
    }

    @Bean
    public JwtAuthenticationFilter jwtAuthenticationFilter() {
        return new JwtAuthenticationFilter(jwtService, userDetailsService);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                /*
                 * CSRF protection defends against a browser being tricked into submitting a
                 * form using cookies it already holds. This API is stateless and authenticates
                 * with an Authorization header, which a cross-site form cannot set, so the
                 * attack does not apply and the protection is turned off. Disabling CSRF on a
                 * cookie-authenticated application would be a serious mistake — the reasoning,
                 * not the line itself, is what matters.
                 */
                .csrf(csrf -> csrf.disable())

                /*
                 * No HttpSession is created or consulted. Every request must carry its own
                 * proof of identity, which is what allows the service to be scaled to several
                 * instances behind a load balancer with no shared session store.
                 */
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(authenticationEntryPoint)  // 401
                        .accessDeniedHandler(accessDeniedHandler))           // 403

                .authorizeHttpRequests(auth -> auth
                        // Public: obtaining a token, and the API documentation.
                        .requestMatchers("/api/v1/auth/**").permitAll()
                        .requestMatchers(
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs",
                                "/v3/api-docs/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()

                        /*
                         * Coarse role gates are declared here, at the edge. The finer rules —
                         * "an agent may change this ticket only if it is assigned to them" —
                         * depend on the ticket itself, which is not known until it is loaded,
                         * so they live in TicketAccessPolicy in the service layer. Declaring
                         * what can be declared here means an unauthorised call is rejected
                         * before it ever touches the database.
                         */
                        .requestMatchers(HttpMethod.POST, "/api/v1/tickets")
                        .hasAnyRole("CUSTOMER", "ADMIN")

                        // Anything not listed above requires a valid token.
                        .anyRequest().authenticated())

                .authenticationProvider(authenticationProvider())

                /*
                 * Our filter runs before the built-in username/password filter, so that a
                 * request arriving with a valid token is already authenticated by the time the
                 * rest of the chain inspects it.
                 */
                .addFilterBefore(jwtAuthenticationFilter(), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
