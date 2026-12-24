package com.rideapp.auth;

/** Names used inside RideApp access tokens. */
public final class AuthClaims {

    /** Claim holding RIDER, DRIVER or ADMIN. The "sub" claim holds the user id (UUID). */
    public static final String ROLE = "role";

    /** Spring Security prefix added to the role: RIDER becomes ROLE_RIDER. */
    public static final String ROLE_PREFIX = "ROLE_";

    private AuthClaims() {
    }
}
