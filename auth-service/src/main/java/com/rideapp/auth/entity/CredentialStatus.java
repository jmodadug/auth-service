package com.rideapp.auth.entity;

/** ACTIVE can log in; DISABLED can't (an admin turned it off). */
public enum CredentialStatus {
    ACTIVE,
    DISABLED
}
