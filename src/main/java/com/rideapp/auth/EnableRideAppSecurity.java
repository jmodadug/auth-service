package com.rideapp.auth;

import org.springframework.context.annotation.Import;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Turns on RideApp security in a service: every request needs a valid access token
 * except health, Swagger and the paths in {@code rideapp.auth.public-paths}.
 * Put it on the application class or any {@code @Configuration} class.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Import(RideAppSecurityConfiguration.class)
public @interface EnableRideAppSecurity {
}
