package com.rideapp.auth.config;

import com.rideapp.auth.constants.ApiPaths;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Lets the websites in app.cors.allowed-origins call the API from a browser: the JSON content type and the
 * Authorization and X-Request-Id headers, and the response's X-Request-Id readable by the page.
 * Any other website is refused (403) by the browser's pre-check. Spring Security applies it (SecurityConfig),
 * so the pre-check is answered before any token check.
 */
@Configuration
public class CorsConfig {

    @Bean
    CorsConfigurationSource corsConfigurationSource(CorsProperties cors) {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(cors.allowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
        config.setAllowedHeaders(List.of("Content-Type", "Accept", "Authorization", ApiPaths.REQUEST_ID_HEADER));
        config.setExposedHeaders(List.of(ApiPaths.REQUEST_ID_HEADER));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration(ApiPaths.API_V1 + "/**", config);
        source.registerCorsConfiguration(ApiPaths.JWKS, config);
        return source;
    }
}
