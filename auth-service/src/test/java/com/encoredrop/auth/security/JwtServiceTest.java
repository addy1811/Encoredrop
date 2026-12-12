package com.encoredrop.auth.security;

import com.encoredrop.auth.config.JwtProperties;
import com.encoredrop.auth.entity.User;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-that-is-at-least-32-bytes-long!!";

    private JwtService service(String secret, long accessMs, long refreshMs) {
        return new JwtService(new JwtProperties(secret, accessMs, refreshMs));
    }

    private User user() {
        User u = new User("a@b.com", "hash", "A B");
        ReflectionTestUtils.setField(u, "id", UUID.randomUUID());
        return u;
    }

    @Test
    void accessTokenIsAcceptedAsAccessAndRejectedAsRefresh() {
        JwtService s = service(SECRET, 60_000, 120_000);
        User u = user();
        String token = s.generateAccessToken(u);

        Optional<Claims> claims = s.parse(token, JwtService.TYPE_ACCESS);

        assertThat(claims).isPresent();
        assertThat(claims.get().getSubject()).isEqualTo(u.getId().toString());
        assertThat(claims.get().get("role", String.class)).isEqualTo("USER");
        assertThat(claims.get().get("email", String.class)).isEqualTo("a@b.com");
        assertThat(s.parse(token, JwtService.TYPE_REFRESH)).isEmpty();
    }

    @Test
    void refreshTokenIsAcceptedAsRefreshAndRejectedAsAccess() {
        JwtService s = service(SECRET, 60_000, 120_000);
        String token = s.generateRefreshToken(user());

        assertThat(s.parse(token, JwtService.TYPE_REFRESH)).isPresent();
        assertThat(s.parse(token, JwtService.TYPE_ACCESS)).isEmpty();
    }

    @Test
    void garbageAndTamperedTokensAreRejected() {
        JwtService s = service(SECRET, 60_000, 120_000);
        String token = s.generateAccessToken(user());
        int i = token.lastIndexOf('.') + 5;
        char flipped = token.charAt(i) == 'A' ? 'B' : 'A';
        String tampered = token.substring(0, i) + flipped + token.substring(i + 1);

        assertThat(s.parse("not.a.token", JwtService.TYPE_ACCESS)).isEmpty();
        assertThat(s.parse("", JwtService.TYPE_ACCESS)).isEmpty();
        assertThat(s.parse(tampered, JwtService.TYPE_ACCESS)).isEmpty();
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService s = service(SECRET, -1_000, -1_000);

        assertThat(s.parse(s.generateAccessToken(user()), JwtService.TYPE_ACCESS)).isEmpty();
    }

    @Test
    void tokenSignedWithAnotherSecretIsRejected() {
        JwtService a = service(SECRET, 60_000, 120_000);
        JwtService b = service("a-completely-different-secret-of-32-bytes-or-more!!", 60_000, 120_000);

        assertThat(b.parse(a.generateAccessToken(user()), JwtService.TYPE_ACCESS)).isEmpty();
    }

    @Test
    void accessTokenTtlIsReportedInSeconds() {
        assertThat(service(SECRET, 900_000, 1).accessTokenTtlSeconds()).isEqualTo(900);
    }
}
