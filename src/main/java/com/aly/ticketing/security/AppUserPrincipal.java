package com.aly.ticketing.security;

import com.aly.ticketing.domain.entity.User;
import com.aly.ticketing.domain.enums.Role;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

/**
 * Adapts our {@link User} entity to Spring Security's {@link UserDetails} contract.
 *
 * <p>Why not make {@code User} itself implement {@code UserDetails}? Because the entity would
 * then be pulled in two directions: JPA wants a mutable bean with a no-arg constructor, and
 * Spring Security wants an immutable credential holder with methods such as
 * {@code isAccountNonLocked()}. Keeping the adapter separate means neither framework's
 * requirements leak into the other's model.
 *
 * <p>An instance of this class is what {@code @AuthenticationPrincipal} injects into a
 * controller method, and what {@code SecurityContextHolder} carries for the duration of a request.
 */
public class AppUserPrincipal implements UserDetails {

    private final User user;

    public AppUserPrincipal(User user) {
        this.user = user;
    }

    public User getUser() {
        return user;
    }

    public Long getId() {
        return user.getId();
    }

    public Role getRole() {
        return user.getRole();
    }

    /** Convenience used throughout the permission rules. */
    public boolean hasRole(Role role) {
        return user.getRole() == role;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        // A single-role model. Were roles ever to become many-to-many, only this line changes.
        return List.of(new SimpleGrantedAuthority(user.getRole().asAuthority()));
    }

    @Override
    public String getPassword() {
        return user.getPassword();
    }

    /**
     * Spring Security calls the login identifier "username". Ours is the email address —
     * the mapping is made here, once, rather than renaming the field in the domain.
     */
    @Override
    public String getUsername() {
        return user.getEmail();
    }

    // The four flags below back features we do not model (expiry, locking, credential
    // rotation). Returning true means "not expired / not locked". They are required by the
    // interface; a future account-suspension feature would be implemented here.

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
