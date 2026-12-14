package com.haven.haven_backend.identity.service;

import com.haven.haven_backend.identity.entity.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.UUID;

@Service
public class JwtService {

    private static final String TOKEN_TYPE_CLAIM = "type";
    private static final String ACCESS_TOKEN_TYPE = "access";
    private static final String REFRESH_TOKEN_TYPE = "refresh";

    public static final Duration REFRESH_TOKEN_TTL = Duration.ofDays(30);

    public record RefreshTokenClaims(UUID userExternalId, String tokenId) {
    }

    @Value("${jwt.secretKey}")
    private String jwtSecretKey;

    private SecretKey getSecretKey() {
        return Keys.hmacShaKeyFor(jwtSecretKey.getBytes(StandardCharsets.UTF_8));
    }

    public String generateAccessToken(User user) {
        return Jwts.builder()
                .subject(user.getExternalId().toString())
                .claim("email", user.getEmail())
                .claim(TOKEN_TYPE_CLAIM, ACCESS_TOKEN_TYPE)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 1000*60*60))
                .signWith(getSecretKey())
                .compact();
    }

    public String generateRefreshToken(User user, String tokenId) {
        return Jwts.builder()
                .subject(user.getExternalId().toString())
                .id(tokenId)
                .claim(TOKEN_TYPE_CLAIM, REFRESH_TOKEN_TYPE)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + REFRESH_TOKEN_TTL.toMillis()))
                .signWith(getSecretKey())
                .compact();
    }

    public UUID getUserExternalIdFromAccessToken(String token) {
        Claims claims = parseClaims(token, ACCESS_TOKEN_TYPE);
        return UUID.fromString(claims.getSubject());
    }

    public RefreshTokenClaims parseRefreshToken(String token) {
        Claims claims = parseClaims(token, REFRESH_TOKEN_TYPE);
        if (claims.getId() == null) {
            throw new MalformedJwtException("Refresh token has no id");
        }
        return new RefreshTokenClaims(UUID.fromString(claims.getSubject()), claims.getId());
    }

    private Claims parseClaims(String token, String expectedType) {
        return Jwts.parser()
                .verifyWith(getSecretKey())
                .require(TOKEN_TYPE_CLAIM, expectedType)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

}
