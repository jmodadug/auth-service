package com.rideapp.auth;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

/**
 * Stateless API security shared by every RideApp service. Imported by {@link EnableRideAppSecurity}.
 * A service can replace any bean here by declaring its own.
 */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity   // turns on @PreAuthorize
@EnableConfigurationProperties(RideAppAuthProperties.class)
public class RideAppSecurityConfiguration {

    /** Always open: health checks and Swagger. */
    static final String[] ALWAYS_PUBLIC = {
            "/actuator/health/**", "/actuator/info",
            "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**"
    };

    @Bean
    @ConditionalOnMissingBean(SecurityFilterChain.class)
    SecurityFilterChain rideAppSecurityFilterChain(HttpSecurity http, RideAppAuthProperties props,
                                                   JwtAuthenticationConverter rideAppJwtAuthenticationConverter)
            throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(ALWAYS_PUBLIC).permitAll();
                    if (!props.publicPaths().isEmpty()) {
                        auth.requestMatchers(props.publicPaths().toArray(String[]::new)).permitAll();
                    }
                    if (!props.adminPaths().isEmpty()) {
                        auth.requestMatchers(props.adminPaths().toArray(String[]::new)).hasRole(Roles.ADMIN);
                    }
                    auth.anyRequest().authenticated();
                })
                .oauth2ResourceServer(rs -> rs.jwt(jwt -> jwt.jwtAuthenticationConverter(rideAppJwtAuthenticationConverter)));
        return http.build();
    }

    /** The shared HS256 key. The account service also signs tokens with it. */
    @Bean
    @ConditionalOnMissingBean(SecretKey.class)
    SecretKey rideAppJwtKey(RideAppAuthProperties props) {
        return jwtKey(props.jwtSecret());
    }

    @Bean
    @ConditionalOnMissingBean(JwtDecoder.class)
    JwtDecoder rideAppJwtDecoder(SecretKey rideAppJwtKey, RideAppAuthProperties props) {
        return jwtDecoder(rideAppJwtKey, props.issuer());
    }

    /** Turns the "role" claim (RIDER, DRIVER, ADMIN) into ROLE_RIDER etc. */
    @Bean
    @ConditionalOnMissingBean(JwtAuthenticationConverter.class)
    JwtAuthenticationConverter rideAppJwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName(AuthClaims.ROLE);
        authorities.setAuthorityPrefix(AuthClaims.ROLE_PREFIX);
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);
        return converter;
    }

    static SecretKey jwtKey(String secret) {
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    static JwtDecoder jwtDecoder(SecretKey key, String issuer) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(issuer));
        return decoder;
    }
}
