package com.aly.ticketing.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Type-safe binding of the {@code app.jwt.*} keys in {@code application.yml}.
 *
 * <p>Preferred over scattering {@code @Value("${app.jwt.secret}")} across classes: the
 * configuration surface is visible in one file, values are validated and converted once, and
 * a test can construct this object directly instead of standing up a Spring context.
 */
@ConfigurationProperties(prefix = "app.jwt")
@Getter
@Setter
public class JwtProperties {

    /**
     * Base64-encoded HMAC secret, at least 256 bits (32 bytes) before encoding.
     *
     * <p>Supplied by the {@code APP_JWT_SECRET} environment variable in every real
     * environment. The default in {@code application.yml} exists so the project runs
     * immediately after clone, and is documented in the README as development-only.
     */
    private String secret;

    /** Token lifetime in milliseconds. */
    private long expirationMillis = 86_400_000L; // 24 hours

    /** Recorded in the {@code iss} claim and required at verification time. */
    private String issuer = "support-ticketing-api";
}
