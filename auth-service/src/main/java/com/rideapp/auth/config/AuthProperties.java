package com.rideapp.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Tokens and passwords, under app.auth in application.yml.
 *
 * @param issuer          the token's "iss": other services accept only tokens with this issuer
 * @param audience        the token's "aud": who the tokens are for
 * @param accessTokenTtl  how long an access token works (short: it can't be taken back)
 * @param refreshTokenTtl how long a login lasts without logging in again
 * @param signing         the key that signs tokens
 * @param password        password and lockout rules
 */
@ConfigurationProperties("app.auth")
public record AuthProperties(String issuer, String audience, Duration accessTokenTtl, Duration refreshTokenTtl,
                             Signing signing, Password password) {

    /**
     * @param keyId              the "kid" in each token and in the published key set; change it when the key changes
     * @param privateKeyPem      RSA private key, PKCS#8 PEM ("-----BEGIN PRIVATE KEY-----"). Set it with the env var
     *                           APP_AUTH_SIGNING_PRIVATEKEYPEM from the secret store; never in application.yml
     * @param generateIfMissing  local and tests only: make a throwaway key at startup when none is set
     *                           (tokens stop working after a restart)
     */
    public record Signing(String keyId, String privateKeyPem, boolean generateIfMissing) {
    }

    /**
     * @param minLength        shortest password accepted
     * @param maxFailedLogins  wrong passwords in a row before the login is locked for a while
     * @param lockDuration     how long a locked login waits
     */
    public record Password(int minLength, int maxFailedLogins, Duration lockDuration) {
    }
}
