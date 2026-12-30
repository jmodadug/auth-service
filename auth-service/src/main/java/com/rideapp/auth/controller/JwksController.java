package com.rideapp.auth.controller;

import com.rideapp.auth.constants.ApiPaths;
import com.rideapp.auth.security.SigningKeys;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * The public keys (JWKS) other services use to check our tokens. Point their
 * spring.security.oauth2.resourceserver.jwt.jwk-set-uri here.
 */
@RestController
@RequiredArgsConstructor
public class JwksController {

    private final SigningKeys keys;

    @Operation(summary = "Public keys that check access tokens (JWKS)")
    @GetMapping(ApiPaths.JWKS)
    public Map<String, Object> keys() {
        return keys.publicKeySet();
    }
}
