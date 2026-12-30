package com.rideapp.auth.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Passwords are at most 72 characters (the BCrypt limit). Log in with the email or the mobile number on the account, and the password. */
public record LoginRequest(@NotBlank @Size(max = 255) String identifier, @NotBlank @Size(max = 72) String password) {

    @Override
    public String toString() {
        return "LoginRequest[identifier=***, password=***]";
    }
}
