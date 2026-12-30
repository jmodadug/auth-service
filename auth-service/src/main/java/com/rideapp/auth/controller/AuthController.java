package com.rideapp.auth.controller;

import com.rideapp.auth.constants.ApiPaths;
import com.rideapp.auth.model.LoginRequest;
import com.rideapp.auth.model.MeResponse;
import com.rideapp.auth.model.RefreshRequest;
import com.rideapp.auth.model.RegisterRequest;
import com.rideapp.auth.model.TokenResponse;
import com.rideapp.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping(ApiPaths.AUTH)
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "Create a login (email and/or mobile number + password) and get tokens")
    @PostMapping(ApiPaths.REGISTER)
    public ResponseEntity<TokenResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @Operation(summary = "Log in with email or mobile number and password")
    @PostMapping(ApiPaths.LOGIN)
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @Operation(summary = "Trade a refresh token for a new access token and a new refresh token")
    @PostMapping(ApiPaths.REFRESH)
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request.refreshToken());
    }

    @Operation(summary = "End this login (the refresh token and the ones it led to stop working)")
    @PostMapping(ApiPaths.LOGOUT)
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest request) {
        authService.logout(request.refreshToken());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Who this access token belongs to")
    @GetMapping(ApiPaths.ME)
    public MeResponse me(@AuthenticationPrincipal Jwt jwt) {
        return authService.me(UUID.fromString(jwt.getSubject()));
    }
}
