package com.aly.ticketing.domain.entity;

import com.aly.ticketing.domain.enums.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/**
 * An account that can authenticate against the API.
 *
 * <p>Note that this class deliberately does <em>not</em> implement Spring Security's
 * {@code UserDetails} interface. Mixing a persistence entity with a security contract
 * couples two concerns that change for different reasons; the adapter lives in
 * {@code com.aly.ticketing.security.AppUserPrincipal} instead.
 */
@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String fullName;

    /**
     * The login identifier. Unique constraint is declared at the database level, not only in
     * Java, so that two concurrent registrations cannot both pass an application-level
     * "does this email exist?" check and both insert.
     */
    @Column(nullable = false, unique = true, length = 180)
    private String email;

    /** BCrypt hash. The plain-text password is never stored or logged. */
    @Column(nullable = false, length = 100)
    private String password;

    /**
     * {@code EnumType.STRING} persists {@code "AGENT"} rather than the ordinal {@code 1}.
     * Ordinals are compact but catastrophically fragile: inserting a new constant in the
     * middle of the enum silently reinterprets every existing row.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
