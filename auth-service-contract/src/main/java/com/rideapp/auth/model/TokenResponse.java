package com.rideapp.auth.model;

import com.rideapp.auth.enums.Role;

import java.util.Set;
import java.util.UUID;

/**
 * The tokens after register, login or refresh. Send the access token as "Authorization: Bearer ..." to every
 * service; when it expires, trade the refresh token for new ones. The refresh token works once: each refresh
 * returns a new one.
 *
 * @param expiresIn        seconds until the access token expires
 * @param refreshExpiresIn seconds until the refresh token expires
 */
public record TokenResponse(
        UUID userId,
        Set<Role> roles,
        String tokenType,
        String accessToken,
        long expiresIn,
        String refreshToken,
        long refreshExpiresIn) {

    @Override
    public String toString() {
        return "TokenResponse[userId=" + userId + ", roles=" + roles + ", tokenType=" + tokenType
                + ", accessToken=***, expiresIn=" + expiresIn + ", refreshToken=***, refreshExpiresIn=" + refreshExpiresIn + "]";
    }
}
