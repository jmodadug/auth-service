package com.rideapp.auth;

import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

/** The signed-in user, read from an access token. */
public record CurrentUser(UUID id, String role) {

    public static CurrentUser from(Jwt jwt) {
        return new CurrentUser(UUID.fromString(jwt.getSubject()), jwt.getClaimAsString(AuthClaims.ROLE));
    }

    public boolean isAdmin() {
        return Roles.ADMIN.equals(role);
    }

    public boolean isDriver() {
        return Roles.DRIVER.equals(role);
    }
}
