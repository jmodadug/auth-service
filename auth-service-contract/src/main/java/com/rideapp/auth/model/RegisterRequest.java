package com.rideapp.auth.model;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Create a login: an email or a mobile number (or both) and a password. Names and the rest of the profile
 * live in account-service, under the same user id.
 */
public record RegisterRequest(
        @Email @Size(max = 255) String email,
        @Size(max = 20) String phone,
        @NotBlank @Size(max = 72) String password) {

    @Override
    public String toString() {
        return "RegisterRequest[email=" + (email == null ? null : "***") + ", phone=" + (phone == null ? null : "***")
                + ", password=***]";
    }
}
