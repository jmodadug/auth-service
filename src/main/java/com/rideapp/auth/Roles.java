package com.rideapp.auth;

/**
 * Role names and ready-made {@code @PreAuthorize} expressions, e.g.
 * {@code @PreAuthorize(Roles.ANY_USER)}.
 */
public final class Roles {

    public static final String RIDER = "RIDER";
    public static final String DRIVER = "DRIVER";
    public static final String ADMIN = "ADMIN";

    public static final String ANY_USER = "hasAnyRole('RIDER', 'DRIVER', 'ADMIN')";
    public static final String DRIVER_ONLY = "hasRole('DRIVER')";
    public static final String DRIVER_OR_ADMIN = "hasAnyRole('DRIVER', 'ADMIN')";
    public static final String ADMIN_ONLY = "hasRole('ADMIN')";

    private Roles() {
    }
}
