package com.rideapp.auth.model;

import com.rideapp.auth.enums.Role;

import java.util.Set;
import java.util.UUID;

/** Who the access token belongs to. Null email or phone are left out of the JSON. */
public record MeResponse(UUID userId, String email, String phone, Set<Role> roles) {
}
