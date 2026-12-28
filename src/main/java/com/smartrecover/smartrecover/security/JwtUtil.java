package com.smartrecover.smartrecover.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Component
public class JwtUtil {

    public static final int MIN_SECRET_BYTES = 32; // 256 bits

    @Value("${jwt.secret:}")
    private String secret;

    @Value("${jwt.expiration:86400000}")
    private long expirationTime;

    @PostConstruct
    public void validateConfiguration() {
        String normalized = secret == null ? "" : secret.trim();
        byte[] keyBytes = normalized.getBytes(StandardCharsets.UTF_8);
        if (normalized.isEmpty() || keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "JWT_SECRET environment variable must be configured with at least "
                            + MIN_SECRET_BYTES + " bytes (256 bits)."
            );
        }
        if (expirationTime <= 0) {
            throw new IllegalStateException("JWT_EXPIRATION must be a positive number of milliseconds.");
        }
    }

    private SecretKey getSigningKey() {
        String normalized = secret == null ? "" : secret.trim();
        byte[] keyBytes = normalized.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET is missing or shorter than 256 bits.");
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public String generateToken(String username) {
        return Jwts.builder()
                .subject(username)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expirationTime))
                .signWith(getSigningKey())
                .compact();
    }

    public String extractUsername(String token) {
        return parseClaims(token).getSubject();
    }

    public boolean validateToken(String token, String username) {
        if (token == null || token.isBlank() || username == null || username.isBlank()) {
            return false;
        }
        try {
            Claims claims = parseClaims(token);
            String extracted = claims.getSubject();
            Date expiration = claims.getExpiration();
            return username.equals(extracted) && expiration != null && expiration.after(new Date());
        } catch (Exception e) {
            return false;
        }
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
