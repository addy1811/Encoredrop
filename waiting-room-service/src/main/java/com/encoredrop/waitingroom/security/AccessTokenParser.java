package com.encoredrop.waitingroom.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

/** Identity comes from the user's access token, never from the request body. */
@Component
public class AccessTokenParser {

    private static final String BEARER = "Bearer ";

    private final SecretKey key;
    private final String issuer;
    private final String audience;

    public AccessTokenParser(@Value("${jwt.secret}") String secret,
                             @Value("${jwt.issuer:encoredrop-auth}") String issuer,
                             @Value("${jwt.audience:encoredrop-api}") String audience) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.issuer = issuer;
        this.audience = audience;
    }

    /** Returns the authenticated user's id, or throws 401. */
    public String requireUserId(String authorization) {
        if (authorization == null || !authorization.startsWith(BEARER)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Log in to join the queue.");
        }
        try {
            Claims claims = Jwts.parser().verifyWith(key).requireIssuer(issuer).requireAudience(audience)
                    .build().parseSignedClaims(authorization.substring(BEARER.length())).getPayload();
            if (!"ACCESS".equals(claims.get("type", String.class)) || claims.getSubject() == null) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Log in to join the queue.");
            }
            return claims.getSubject();
        } catch (JwtException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Your session expired. Log in again.");
        }
    }
}
