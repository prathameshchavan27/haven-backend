package com.haven.haven_backend.identity.service;

import com.haven.haven_backend.identity.entity.User;
import com.haven.haven_backend.support.TestSecurity;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = "test-secret-key-that-is-long-enough-for-hs256-signing";

    private final JwtService jwtService = new JwtService();
    private final UUID externalId = UUID.randomUUID();
    private User user;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(jwtService, "jwtSecretKey", SECRET);
        user = TestSecurity.user(1L, externalId);
    }

    @Test
    void accessTokenRoundTripsToUserExternalId() {
        String token = jwtService.generateAccessToken(user);

        assertThat(jwtService.getUserExternalIdFromAccessToken(token)).isEqualTo(externalId);
    }

    @Test
    void accessTokenCarriesEmailAndExpiresInAnHour() {
        String token = jwtService.generateAccessToken(user);

        var claims = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .build()
                .parseSignedClaims(token)
                .getPayload();
        assertThat(claims.get("email", String.class)).isEqualTo(user.getEmail());
        assertThat(claims.get("type", String.class)).isEqualTo("access");
        long lifetime = claims.getExpiration().getTime() - claims.getIssuedAt().getTime();
        assertThat(lifetime).isBetween(59 * 60 * 1000L, 61 * 60 * 1000L);
    }

    @Test
    void refreshTokenRoundTripsAndLastsThirtyDays() {
        String token = jwtService.generateRefreshToken(user, "token-1");

        assertThat(jwtService.parseRefreshToken(token))
                .isEqualTo(new JwtService.RefreshTokenClaims(externalId, "token-1"));
        var claims = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .build()
                .parseSignedClaims(token)
                .getPayload();
        assertThat(claims.get("type", String.class)).isEqualTo("refresh");
        long days = (claims.getExpiration().getTime() - claims.getIssuedAt().getTime()) / (24 * 60 * 60 * 1000L);
        assertThat(days).isEqualTo(30);
    }

    @Test
    void rejectsTamperedToken() {
        String token = jwtService.generateAccessToken(user);
        String[] parts = token.split("\\.");
        String forgedPayload = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString(("{\"sub\":\"" + UUID.randomUUID() + "\"}").getBytes(StandardCharsets.UTF_8));
        String tampered = parts[0] + "." + forgedPayload + "." + parts[2];

        assertThatThrownBy(() -> jwtService.getUserExternalIdFromAccessToken(tampered))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsTokenSignedWithAnotherKey() {
        String foreign = Jwts.builder()
                .subject(externalId.toString())
                .signWith(Keys.hmacShaKeyFor("another-secret-key-that-is-also-long-enough-32b".getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThatThrownBy(() -> jwtService.getUserExternalIdFromAccessToken(foreign))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void rejectsExpiredToken() {
        String expired = Jwts.builder()
                .subject(externalId.toString())
                .claim("type", "access")
                .issuedAt(new Date(System.currentTimeMillis() - 120_000))
                .expiration(new Date(System.currentTimeMillis() - 60_000))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThatThrownBy(() -> jwtService.getUserExternalIdFromAccessToken(expired))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void rejectsGarbage() {
        assertThatThrownBy(() -> jwtService.getUserExternalIdFromAccessToken("not-a-jwt"))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void refreshTokenIsRejectedAsAccessToken() {
        String token = jwtService.generateRefreshToken(user, "token-1");

        assertThatThrownBy(() -> jwtService.getUserExternalIdFromAccessToken(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void accessTokenIsRejectedAsRefreshToken() {
        String token = jwtService.generateAccessToken(user);

        assertThatThrownBy(() -> jwtService.parseRefreshToken(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void tokenWithoutTypeIsRejected() {
        String untyped = Jwts.builder()
                .subject(externalId.toString())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThatThrownBy(() -> jwtService.getUserExternalIdFromAccessToken(untyped))
                .isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> jwtService.parseRefreshToken(untyped))
                .isInstanceOf(JwtException.class);
    }

    @Test
    void refreshTokenWithoutIdIsRejected() {
        String noId = Jwts.builder()
                .subject(externalId.toString())
                .claim("type", "refresh")
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
                .compact();

        assertThatThrownBy(() -> jwtService.parseRefreshToken(noId))
                .isInstanceOf(JwtException.class);
    }
}
