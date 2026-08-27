package com.aly.ticketing.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

/**
 * Opens the H2 web console, and <em>only</em> when the {@code h2} profile is active.
 *
 * <p>{@code @Profile("h2")} means this class is not even instantiated in any other profile, so
 * the exceptions it makes cannot exist in a MySQL deployment. That is the point: the console is
 * an unauthenticated window onto the whole database, and permitting it unconditionally in
 * {@code SecurityConfig} would be a real vulnerability rather than a convenience.
 *
 * <p>Two exceptions are needed, and both are worth understanding:
 * <ul>
 *   <li><strong>Frame options.</strong> The console's UI is built from HTML frames. Spring
 *       Security sends {@code X-Frame-Options: DENY} by default to prevent clickjacking, which
 *       renders the console blank. It is relaxed to same-origin here.</li>
 *   <li><strong>CSRF.</strong> The console posts forms without a CSRF token.</li>
 * </ul>
 *
 * <p>{@code @Order(Ordered.HIGHEST_PRECEDENCE)} makes this chain be consulted before the main
 * one in {@code SecurityConfig}. Spring Security uses the first chain whose matcher accepts the
 * request, so a narrowly-matched chain must come first or the broad {@code anyRequest()} rule
 * would swallow it.
 */
@Configuration
@Profile("h2")
public class H2ConsoleSecurityConfig {

    /**
     * Note that {@code @Order} is on the {@code @Bean} method, not on the class. Spring
     * Security orders the {@link SecurityFilterChain} beans themselves, and it reads the
     * annotation from the factory method that produced each one — an {@code @Order} on the
     * enclosing configuration class is silently ignored here.
     */
    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public SecurityFilterChain h2ConsoleFilterChain(HttpSecurity http) throws Exception {
        http
                // This chain handles only /h2-console/** — everything else falls through
                // to the application's main filter chain.
                .securityMatcher(AntPathRequestMatcher.antMatcher("/h2-console/**"))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .csrf(csrf -> csrf.disable())
                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()));

        return http.build();
    }
}
