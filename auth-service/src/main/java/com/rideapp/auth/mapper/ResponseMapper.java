package com.rideapp.auth.mapper;

import com.rideapp.auth.entity.Credential;
import com.rideapp.auth.model.MeResponse;
import com.rideapp.auth.model.TokenResponse;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.util.Set;

/** Entity to response. Services never return entities. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ResponseMapper {

    public static final String BEARER = "Bearer";

    public static TokenResponse toTokenResponse(Credential credential, String accessToken, Duration accessTtl,
                                                String refreshToken, Duration refreshTtl) {
        return new TokenResponse(credential.getUserId(), Set.copyOf(credential.getRoles()), BEARER, accessToken,
                accessTtl.toSeconds(), refreshToken, refreshTtl.toSeconds());
    }

    public static MeResponse toMeResponse(Credential credential) {
        return new MeResponse(credential.getUserId(), credential.getEmail(), credential.getPhone(),
                Set.copyOf(credential.getRoles()));
    }
}
