package com.aly.ticketing.security;

import com.aly.ticketing.domain.entity.User;
import com.aly.ticketing.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tells Spring Security how to look a user up.
 *
 * <p>This single bean is used by two different flows:
 * <ul>
 *   <li><strong>Login</strong> — {@code DaoAuthenticationProvider} calls it to fetch the
 *       stored hash, then compares the submitted password against it with the
 *       {@code PasswordEncoder}.</li>
 *   <li><strong>Every authenticated request</strong> — {@link JwtAuthenticationFilter} calls
 *       it to reload the user named in the token.</li>
 * </ul>
 *
 * <p>Reloading on every request costs one indexed lookup but means a role change or a
 * deletion takes effect immediately, instead of only when the token expires. That is the
 * right trade-off for a support system where an agent's access may need to be revoked now.
 */
@Service
@RequiredArgsConstructor
public class AppUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("No user found with email " + email));
        return new AppUserPrincipal(user);
    }
}
