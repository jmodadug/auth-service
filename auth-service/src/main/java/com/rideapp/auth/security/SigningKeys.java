package com.rideapp.auth.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.rideapp.auth.config.AuthProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.InvalidKeySpecException;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;
import java.util.Map;

/**
 * The RSA key pair that signs access tokens (RS256). The private key comes from app.auth.signing.private-key-pem
 * (an env var from the secret store); the public half is published at /.well-known/jwks.json so every other
 * service can check tokens without sharing any secret. Locally and in tests a throwaway key can be generated.
 */
@Slf4j
@Component
public class SigningKeys {

    private static final int GENERATED_KEY_BITS = 2048;

    private final RSAKey key;

    public SigningKeys(AuthProperties properties) {
        AuthProperties.Signing signing = properties.signing();
        KeyPair pair;
        if (signing.privateKeyPem() != null && !signing.privateKeyPem().isBlank()) {
            pair = fromPem(signing.privateKeyPem());
        } else if (signing.generateIfMissing()) {
            log.warn("No signing key set: generated a throwaway one. Tokens stop working after a restart (local/tests only)");
            pair = generate();
        } else {
            throw new IllegalStateException(
                    "No token signing key. Set APP_AUTH_SIGNING_PRIVATEKEYPEM (PKCS#8 PEM) from the secret store");
        }
        this.key = new RSAKey.Builder((RSAPublicKey) pair.getPublic())
                .privateKey(pair.getPrivate())
                .keyID(signing.keyId())
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .build();
    }

    /** The full key, with the private half: only for signing. */
    public RSAKey signingKey() {
        return key;
    }

    public RSAPublicKey publicKey() {
        try {
            return key.toRSAPublicKey();
        } catch (com.nimbusds.jose.JOSEException e) {
            throw new IllegalStateException("Signing key has no public half", e);
        }
    }

    /** The public key set (JWKS) as JSON-ready data. Never contains the private half. */
    public Map<String, Object> publicKeySet() {
        return new JWKSet(key.toPublicJWK()).toJSONObject();
    }

    private static KeyPair fromPem(String pem) {
        try {
            String base64 = pem.replaceAll("-----(BEGIN|END) PRIVATE KEY-----", "").replaceAll("\\s", "");
            KeyFactory factory = KeyFactory.getInstance("RSA");
            var privateKey = (RSAPrivateCrtKey) factory.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(base64)));
            var publicKey = factory.generatePublic(new RSAPublicKeySpec(privateKey.getModulus(), privateKey.getPublicExponent()));
            return new KeyPair(publicKey, privateKey);
        } catch (NoSuchAlgorithmException | InvalidKeySpecException | IllegalArgumentException | ClassCastException e) {
            throw new IllegalStateException("The token signing key isn't a valid RSA PKCS#8 PEM", e);
        }
    }

    private static KeyPair generate() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(GENERATED_KEY_BITS);
            return generator.generateKeyPair();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("RSA is not available", e);
        }
    }
}
