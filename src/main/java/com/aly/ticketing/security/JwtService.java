package com.aly.ticketing.security;

import com.aly.ticketing.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.Optional;

/**
 * Creates and verifies JSON Web Tokens.
 *
 * <p>A JWT is three base64url segments separated by dots: {@code header.payload.signature}.
 * The header and payload are <em>encoded, not encrypted</em> — anyone can read them. What the
 * signature guarantees is integrity: the payload has not been altered since we signed it.
 * Nothing secret ever goes in a JWT; here the payload holds only the user's email and role.
 *
 * <p>This class is the exact counterpart of {@code jwt.sign()} / {@code jwt.verify()} from the
 * Node {@code jsonwebtoken} package.
 */
@Service
@RequiredArgsConstructor
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_USER_ID = "uid";

    private final JwtProperties jwtProperties;

    /**
     * Derives the HMAC signing key from the configured secret.
     *
     * <p>Built on every call rather than cached in a field: key derivation is inexpensive, and
     * a fresh {@link SecretKey} avoids holding long-lived key material in a mutable field.
     * {@code Keys.hmacShaKeyFor} rejects a secret shorter than 256 bits, which is a deliberate
     * guard in the library against weak keys.
     */
    private SecretKey signingKey() {
        byte[] keyBytes = Decoders.BASE64.decode(jwtProperties.getSecret());
        return Keys.hmacShaKeyFor(keyBytes);
    }

    /**
     * Issues a signed token for the given principal.
     *
     * <p>The subject is the email, because that is what {@code UserDetailsService} looks up.
     * The role and user id are carried as extra claims purely as a convenience for clients;
     * the server never trusts them for authorization — it reloads the user from the database
     * on every request.
     */
    public String generateToken(AppUserPrincipal principal) {
        Date issuedAt = new Date();
        Date expiration = new Date(issuedAt.getTime() + jwtProperties.getExpirationMillis());

        return Jwts.builder()
                .subject(principal.getUsername())
                .claim(CLAIM_ROLE, principal.getRole().name())
                .claim(CLAIM_USER_ID, principal.getId())
                .issuer(jwtProperties.getIssuer())
                .issuedAt(issuedAt)
                .expiration(expiration)
                .signWith(signingKey())
                .compact();
    }

    /**
     * Verifies the signature and expiry, returning the subject (email) when the token is valid.
     *
     * <p>Returns an empty {@link Optional} instead of throwing, because an invalid token is an
     * entirely expected condition on a public endpoint — an expired session is not an
     * exceptional event, and using exceptions for it would mean a try/catch on the hot path of
     * every request.
     */
    public Optional<String> extractSubjectIfValid(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey())
                    .requireIssuer(jwtProperties.getIssuer())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            return Optional.ofNullable(claims.getSubject());

        } catch (ExpiredJwtException ex) {
            log.debug("Rejected expired JWT for subject {}", ex.getClaims().getSubject());
            return Optional.empty();
        } catch (JwtException | IllegalArgumentException ex) {
            // Covers a bad signature, a malformed token, an unsupported algorithm and an empty string.
            log.debug("Rejected invalid JWT: {}", ex.getMessage());
            return Optional.empty();
        }
    }

    /** Token lifetime in seconds, returned to the client so it knows when to re-authenticate. */
    public long getExpirationSeconds() {
        return jwtProperties.getExpirationMillis() / 1000;
    }
}
