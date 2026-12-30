package com.rideapp.auth.enums;

/** What a user may do. Sent in the token's "roles" claim; services check it with hasRole("DRIVER") and so on. */
public enum Role {
    RIDER,
    DRIVER,
    ADMIN
}
