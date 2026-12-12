package com.encoredrop.inventory.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

class AdmissionTokenValidatorTest {

    private static final String SECRET = "unit-test-secret-that-is-at-least-32-bytes-long!!";
    private static final String OTHER_SECRET = "a-completely-different-secret-of-32-bytes-or-more!!";

    private final AdmissionTokenValidator validator = new AdmissionTokenValidator(SECRET);

    /** Builds a token the same way waiting-room-service's AdmissionTokenIssuer does. */
    private String token(String secret, String type, String eventId, long ttlMs) {
        SecretKey key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        return Jwts.builder()
                .subject("user-1")
                .claim("type", type)
                .claim("eventId", eventId)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + ttlMs))
                .signWith(key)
                .compact();
    }

    @Test
    void validAdmissionTokenForTheEventIsAccepted() {
        String t = token(SECRET, "WAITING_ROOM_ADMISSION", "event-1", 60_000);

        assertThat(validator.validate(t, "event-1")).isPresent();
    }

    @Test
    void tokenWithoutTheAdmissionTypeIsRejected() {
        assertThat(validator.validate(token(SECRET, "ACCESS", "event-1", 60_000), "event-1")).isEmpty();
    }

    @Test
    void tokenForAnotherEventIsRejected() {
        String t = token(SECRET, "WAITING_ROOM_ADMISSION", "event-2", 60_000);

        assertThat(validator.validate(t, "event-1")).isEmpty();
    }

    @Test
    void expiredTokenIsRejected() {
        String t = token(SECRET, "WAITING_ROOM_ADMISSION", "event-1", -1_000);

        assertThat(validator.validate(t, "event-1")).isEmpty();
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        String t = token(OTHER_SECRET, "WAITING_ROOM_ADMISSION", "event-1", 60_000);

        assertThat(validator.validate(t, "event-1")).isEmpty();
    }

    @Test
    void garbageIsRejected() {
        assertThat(validator.validate("not.a.token", "event-1")).isEmpty();
    }
}
