package com.encoredrop.waitingroom.security;

import com.encoredrop.waitingroom.config.WaitingRoomProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
 
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

@Component 
public class AdmissionTokenIssuer {
    private final SecretKey signingKey;
    private final WaitingRoomProperties properties;

    public AdmissionTokenIssuer(@Value("${jwt.secret}") String secret, WaitingRoomProperties properties){
         this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
         this.properties = properties;
}

public String issue(String eventId , String userId){
    Instant now = Instant.now();
    Instant expiry = now.plusSeconds(properties.admissionTokenTtlSeconds());

    return Jwts.builder()
              .subject(userId)
              .claim("type", "WAITING_ROOM_ADMISSION")
              .claim("eventId", eventId)
              .issuedAt(Date.from(now))
              .expiration(Date.from(expiry))
              .signWith(signingKey)
              .compact();
}
 public Optional<Claims> validate(String token, String expectedEventId) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
 
            boolean isAdmissionToken = "WAITING_ROOM_ADMISSION".equals(claims.get("type", String.class));
            boolean matchesEvent = expectedEventId.equals(claims.get("eventId", String.class));
 
            if (isAdmissionToken && matchesEvent) {
                return Optional.of(claims);
            }
            return Optional.empty();
        } catch (JwtException | IllegalArgumentException e) {
            // Expired, malformed, or signature mismatch — all treated as "not admitted"
            return Optional.empty();
        }
    }
}
