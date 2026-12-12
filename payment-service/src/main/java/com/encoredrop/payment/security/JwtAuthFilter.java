package com.encoredrop.payment.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

/**
 * Deny by default. /api/** needs a valid ACCESS token (signature, expiry, issuer, audience, type);
 * /internal/** needs the shared service key. The user's id and role are put on the request, so
 * controllers never read identity from a request body.
 */
@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    public static final String ATTR_USER_ID = "userId";
    public static final String ATTR_ROLE = "role";
    private static final String BEARER = "Bearer ";

    private final SecretKey key;
    private final String issuer;
    private final String audience;
    private final byte[] internalKey;

    public JwtAuthFilter(@Value("${jwt.secret}") String secret,
                         @Value("${jwt.issuer:encoredrop-auth}") String issuer,
                         @Value("${jwt.audience:encoredrop-api}") String audience,
                         @Value("${security.internal-api-key}") String internalKey) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.issuer = issuer;
        this.audience = audience;
        this.internalKey = internalKey.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/actuator/health") || path.equals("/api/payments/razorpay/webhook");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();

        if (path.startsWith("/internal/")) {
            String supplied = request.getHeader("X-Internal-Key");
            if (supplied != null && MessageDigest.isEqual(internalKey, supplied.getBytes(StandardCharsets.UTF_8))) {
                chain.doFilter(request, response);
            } else {
                reject(response, 403, "FORBIDDEN", "Internal endpoint.");
            }
            return;
        }

        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith(BEARER)) {
            reject(response, 401, "UNAUTHORIZED", "Log in to continue.");
            return;
        }
        try {
            Claims claims = Jwts.parser().verifyWith(key).requireIssuer(issuer).requireAudience(audience)
                    .build().parseSignedClaims(header.substring(BEARER.length())).getPayload();
            if (!"ACCESS".equals(claims.get("type", String.class))) {
                reject(response, 401, "UNAUTHORIZED", "Log in to continue.");
                return;
            }
            request.setAttribute(ATTR_USER_ID, UUID.fromString(claims.getSubject()));
            request.setAttribute(ATTR_ROLE, String.valueOf(claims.get("role", String.class)));
        } catch (JwtException | IllegalArgumentException e) {
            reject(response, 401, "UNAUTHORIZED", "Your session expired. Log in again.");
            return;
        }
        chain.doFilter(request, response);
    }

    private void reject(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"" + code + "\",\"message\":\"" + message + "\"}");
    }
}
