package com.aly.ticketing.repository;

import com.aly.ticketing.domain.entity.User;
import com.aly.ticketing.domain.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Spring Data JPA repository for {@link User}.
 *
 * <p>No implementation class is written by hand. Spring Data parses each method <em>name</em>
 * at startup and generates the query: {@code findByEmail} becomes
 * {@code SELECT u FROM User u WHERE u.email = ?1}. A typo such as {@code findByEmial} fails
 * at application startup, not at request time.
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * Returns {@link Optional} rather than a nullable {@code User}, which makes the
     * "may not exist" case impossible to overlook at the call site.
     */
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<User> findByIdAndRole(Long id, Role role);
}
