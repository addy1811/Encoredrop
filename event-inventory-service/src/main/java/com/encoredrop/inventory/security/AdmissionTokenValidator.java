package com.encoredrop.inventory.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

@Component 
public class AdmissionTokenValidator {
    
    private final SecretKey signingKey;

    public AdmissionTokenValidator(@Value("${jwt.secret}") String secret){
         this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

     /**
     * Returns the token's claims only if it's a signed, unexpired
     * WAITING_ROOM_ADMISSION token issued for exactly this eventId.
     * Anything else (wrong event, wrong type, expired, tampered) is
     * treated identically — a seat hold with no valid admission.
     */

     public Optional<Claims> validate(String token, String expectedEventId){
         try{
            Claims claims = Jwts.parser().verifyWith(signingKey)
                              .build().parseSignedClaims(token).getPayload();

            boolean isAdmissionToken = "WAITING_ROOM_ADMISSION".equals(claims.get("type", String.class));

              boolean matchesEvent = expectedEventId.equals(claims.get("eventId", String.class));
 
            if (isAdmissionToken && matchesEvent) {
                return Optional.of(claims);
            }
            return Optional.empty();
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
            }
         }
     }
