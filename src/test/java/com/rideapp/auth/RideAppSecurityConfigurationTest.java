package com.rideapp.auth;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RideAppSecurityConfigurationTest {

    private static final String SECRET = "test-secret-test-secret-test-secret-123";
    private final SecretKey key = RideAppSecurityConfiguration.jwtKey(SECRET);

    private String token(String issuer, String role, UUID userId, Instant expires) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer).subject(userId.toString())
                .issuedAt(expires.minusSeconds(900)).expiresAt(expires)
                .claim(AuthClaims.ROLE, role).build();
        return new NimbusJwtEncoder(new ImmutableSecret<>(key))
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    @Test
    void validTokenGivesUserAndRole() {
        UUID id = UUID.randomUUID();
        JwtDecoder decoder = RideAppSecurityConfiguration.jwtDecoder(key, RideAppAuthProperties.DEFAULT_ISSUER);
        Jwt jwt = decoder.decode(token(RideAppAuthProperties.DEFAULT_ISSUER, Roles.DRIVER, id, Instant.now().plusSeconds(600)));

        CurrentUser user = CurrentUser.from(jwt);
        assertThat(user.id()).isEqualTo(id);
        assertThat(user.isDriver()).isTrue();
        assertThat(user.isAdmin()).isFalse();

        List<String> authorities = new RideAppSecurityConfiguration().rideAppJwtAuthenticationConverter()
                .convert(jwt).getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
        assertThat(authorities).contains("ROLE_DRIVER");
    }

    @Test
    void wrongIssuerIsRejected() {
        JwtDecoder decoder = RideAppSecurityConfiguration.jwtDecoder(key, RideAppAuthProperties.DEFAULT_ISSUER);
        String other = token("someone-else", Roles.RIDER, UUID.randomUUID(), Instant.now().plusSeconds(600));
        assertThatThrownBy(() -> decoder.decode(other)).isInstanceOf(JwtException.class);
    }

    @Test
    void expiredTokenIsRejected() {
        JwtDecoder decoder = RideAppSecurityConfiguration.jwtDecoder(key, RideAppAuthProperties.DEFAULT_ISSUER);
        String old = token(RideAppAuthProperties.DEFAULT_ISSUER, Roles.RIDER, UUID.randomUUID(), Instant.now().minusSeconds(3600));
        assertThatThrownBy(() -> decoder.decode(old)).isInstanceOf(JwtException.class);
    }

    @Test
    void shortSecretFailsAtStartup() {
        assertThatThrownBy(() -> new RideAppAuthProperties("too-short", null, null, null))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void defaults() {
        RideAppAuthProperties props = new RideAppAuthProperties(SECRET, null, null, null);
        assertThat(props.issuer()).isEqualTo("svc-account-service");
        assertThat(props.publicPaths()).isEmpty();
        assertThat(props.adminPaths()).containsExactly("/v1/admin/**");
    }
}
