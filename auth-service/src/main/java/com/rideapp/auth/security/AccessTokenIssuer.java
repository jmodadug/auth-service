package com.rideapp.auth.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.rideapp.auth.config.AuthProperties;
import com.rideapp.auth.enums.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.UUID;

/**
 * Signs access tokens (JWT, RS256). Claims: iss, aud, sub = user id, iat, exp, jti, roles = ["RIDER", ...].
 * Other services check them with Spring Security's resource server and the keys at /.well-known/jwks.json.
 */
@Component
@RequiredArgsConstructor
public class AccessTokenIssuer {

    public static final String ROLES_CLAIM = "roles";

    private final AuthProperties properties;
    private final SigningKeys keys;
    private final Clock clock;

    public String issue(UUID userId, Collection<Role> roles) {
        Instant now = Instant.now(clock);
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(properties.issuer())
                .audience(properties.audience())
                .subject(userId.toString())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(properties.accessTokenTtl())))
                .jwtID(UUID.randomUUID().toString())
                .claim(ROLES_CLAIM, roles.stream().map(Role::name).sorted().toList())
                .build();
        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.RS256)
                .keyID(keys.signingKey().getKeyID())
                .type(JOSEObjectType.JWT)
                .build();
        try {
            SignedJWT jwt = new SignedJWT(header, claims);
            jwt.sign(new RSASSASigner(keys.signingKey()));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException("Could not sign the access token", e);
        }
    }
}
