package com.encoredrop.inventory.security;

import com.encoredrop.inventory.exception.EventApiException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/** Checks the access token auth-service issued: signature, expiry, issuer, audience and type. */
@Component
public class AccessTokenValidator {

    private static final String BEARER = "Bearer ";
    private static final Set<String> ORGANIZER_ROLES = Set.of("ORGANIZER", "ADMIN");

    private final SecretKey signingKey;
    private final String issuer;
    private final String audience;

    public AccessTokenValidator(@Value("${jwt.secret}") String secret,
                                @Value("${jwt.issuer:encoredrop-auth}") String issuer,
                                @Value("${jwt.audience:encoredrop-api}") String audience) {
        this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.issuer = issuer;
        this.audience = audience;
    }

    public Claims requireOrganizer(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith(BEARER)) {
            throw EventApiException.unauthorized("Log in to continue.");
        }

        Claims claims;
        try {
            claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .requireIssuer(issuer)
                    .requireAudience(audience)
                    .build()
                    .parseSignedClaims(authorizationHeader.substring(BEARER.length()))
                    .getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            throw EventApiException.unauthorized("Your session expired. Log in again.");
        }

        if (!"ACCESS".equals(claims.get("type", String.class))) {
            throw EventApiException.unauthorized("Log in to continue.");
        }
        if (!ORGANIZER_ROLES.contains(claims.get("role", String.class))) {
            throw EventApiException.forbidden("Only organizers can do this.");
        }
        return claims;
    }
}
