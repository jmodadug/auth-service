package com.rideapp.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Settings under {@code rideapp.auth} in application.yml.
 *
 * @param jwtSecret   HS256 key shared by every service (JWT_SECRET), at least 32 characters
 * @param issuer      expected "iss" claim; the account service issues tokens
 * @param publicPaths extra paths open without a token, e.g. /v1/auth/**
 * @param adminPaths  paths only ADMIN may call
 */
@ConfigurationProperties("rideapp.auth")
public record RideAppAuthProperties(String jwtSecret, String issuer, List<String> publicPaths, List<String> adminPaths) {

    public static final String DEFAULT_ISSUER = "svc-account-service";

    public RideAppAuthProperties {
        if (jwtSecret == null || jwtSecret.length() < 32) {
            throw new IllegalStateException("rideapp.auth.jwt-secret (JWT_SECRET) must be at least 32 characters");
        }
        issuer = (issuer == null || issuer.isBlank()) ? DEFAULT_ISSUER : issuer;
        publicPaths = publicPaths == null ? List.of() : List.copyOf(publicPaths);
        adminPaths = adminPaths == null ? List.of("/v1/admin/**") : List.copyOf(adminPaths);
    }
}
