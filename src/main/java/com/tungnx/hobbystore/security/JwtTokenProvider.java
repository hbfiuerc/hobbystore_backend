package com.tungnx.hobbystore.security;

import java.security.Key;
import java.util.Date;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;

@Component
public class JwtTokenProvider {

    private static final Logger log = LoggerFactory.getLogger(JwtTokenProvider.class);
    private static final int MIN_SECRET_BYTES = 32;

    private final String jwtSecret;
    private final long jwtExpirationMilliseconds;
    private Key signingKey;

    public JwtTokenProvider(
            @Value("${app.jwt-secret}") String jwtSecret,
            @Value("${app.jwt-expiration-milliseconds:604800000}") long jwtExpirationMilliseconds) {
        this.jwtSecret = jwtSecret;
        this.jwtExpirationMilliseconds = jwtExpirationMilliseconds;
    }

    @PostConstruct
    void initializeKey() {
        if (!StringUtils.hasText(jwtSecret)) {
            throw new IllegalStateException("JWT_SECRET is required and must be Base64 encoded");
        }

        byte[] decodedSecret;
        try {
            decodedSecret = Decoders.BASE64.decode(jwtSecret);
        } catch (RuntimeException ex) {
            throw new IllegalStateException("JWT_SECRET must be valid Base64", ex);
        }

        if (decodedSecret.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET must contain at least 32 random bytes");
        }
        signingKey = Keys.hmacShaKeyFor(decodedSecret);
    }

    public String generateTokenFromUsername(String username) {
        return buildToken(username);
    }

    public String generateToken(Authentication authentication) {
        return buildToken(authentication.getName());
    }

    private String buildToken(String subject) {
        Date now = new Date();
        Date expiresAt = new Date(now.getTime() + jwtExpirationMilliseconds);
        return Jwts.builder()
                .setSubject(subject)
                .setIssuedAt(now)
                .setExpiration(expiresAt)
                .signWith(signingKey, SignatureAlgorithm.HS256)
                .compact();
    }

    public String getUsername(String token) {
        Claims claims = Jwts.parserBuilder()
                .setSigningKey(signingKey)
                .build()
                .parseClaimsJws(token)
                .getBody();
        return claims.getSubject();
    }

    public boolean validateToken(String token) {
        try {
            Jwts.parserBuilder().setSigningKey(signingKey).build().parseClaimsJws(token);
            return true;
        } catch (ExpiredJwtException ex) {
            log.debug("Expired JWT token");
        } catch (JwtException | IllegalArgumentException ex) {
            log.debug("Invalid JWT token");
        }
        return false;
    }
}
