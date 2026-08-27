package com.aly.ticketing.config;

import com.aly.ticketing.domain.entity.User;
import com.aly.ticketing.domain.enums.Role;
import com.aly.ticketing.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Creates one account per role on first start, so the API can be exercised immediately after
 * {@code docker compose up} without anyone having to register three users by hand.
 *
 * <p>{@code @ConditionalOnProperty} means the bean is only created when
 * {@code app.seed-demo-data} is {@code true}. It is enabled in the development and Docker
 * profiles and off by default, so this can never run in a production deployment and create
 * accounts with known passwords.
 *
 * <p>{@link CommandLineRunner} is Spring Boot's hook for "run once, after the context is ready".
 */
@Component
@ConditionalOnProperty(name = "app.seed-demo-data", havingValue = "true")
@RequiredArgsConstructor
public class DemoDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    private static final String DEMO_PASSWORD = "Password123!";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(String... args) {

        // Idempotent: restarting the application must not attempt to insert the users again.
        if (userRepository.count() > 0) {
            log.info("Users already present; skipping demo data seeding");
            return;
        }

        List<User> demoUsers = List.of(
                buildUser("Demo Admin", "admin@demo.com", Role.ADMIN),
                buildUser("Demo Agent", "agent@demo.com", Role.AGENT),
                buildUser("Second Agent", "agent2@demo.com", Role.AGENT),
                buildUser("Demo Customer", "customer@demo.com", Role.CUSTOMER));

        userRepository.saveAll(demoUsers);

        log.info("Seeded {} demo accounts (password for all: {})", demoUsers.size(), DEMO_PASSWORD);
    }

    private User buildUser(String fullName, String email, Role role) {
        return User.builder()
                .fullName(fullName)
                .email(email)
                .password(passwordEncoder.encode(DEMO_PASSWORD))
                .role(role)
                .build();
    }
}
