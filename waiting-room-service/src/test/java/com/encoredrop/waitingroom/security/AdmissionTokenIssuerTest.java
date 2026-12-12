package com.encoredrop.waitingroom.security;

import com.encoredrop.waitingroom.config.WaitingRoomProperties;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class AdmissionTokenIssuerTest {

    private static final String SECRET = "unit-test-secret-that-is-at-least-32-bytes-long!!";

    private AdmissionTokenIssuer issuer(String secret, long ttlSeconds) {
        return new AdmissionTokenIssuer(secret, new WaitingRoomProperties(200, 2000L, ttlSeconds));
    }

    @Test
    void issuedTokenCarriesTypeEventAndUserAndValidates() {
        AdmissionTokenIssuer issuer = issuer(SECRET, 120);

        String token = issuer.issue("event-1", "user-1");
        Optional<Claims> claims = issuer.validate(token, "event-1");

        assertThat(claims).isPresent();
        assertThat(claims.get().getSubject()).isEqualTo("user-1");
        assertThat(claims.get().get("eventId", String.class)).isEqualTo("event-1");
        // regression: the type claim was once missing, so nobody was ever admitted
        assertThat(claims.get().get("type", String.class)).isEqualTo("WAITING_ROOM_ADMISSION");
    }

    @Test
    void tokenForAnotherEventIsRejected() {
        AdmissionTokenIssuer issuer = issuer(SECRET, 120);

        assertThat(issuer.validate(issuer.issue("event-1", "user-1"), "event-2")).isEmpty();
    }

    @Test
    void garbageTokenIsRejected() {
        assertThat(issuer(SECRET, 120).validate("not.a.token", "event-1")).isEmpty();
    }

    @Test
    void expiredTokenIsRejected() {
        AdmissionTokenIssuer issuer = issuer(SECRET, -10);

        assertThat(issuer.validate(issuer.issue("event-1", "user-1"), "event-1")).isEmpty();
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        AdmissionTokenIssuer a = issuer(SECRET, 120);
        AdmissionTokenIssuer b = issuer("a-completely-different-secret-of-32-bytes-or-more!!", 120);

        assertThat(b.validate(a.issue("event-1", "user-1"), "event-1")).isEmpty();
    }
}
