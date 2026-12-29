package com.rideapp.auth.constants;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** Every path of the auth service, in one place. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class ApiPaths {

    public static final String API_V1 = "/v1";

    /** Ties log lines of one request together; sent back on every response. */
    public static final String REQUEST_ID_HEADER = "X-Request-Id";

    public static final String AUTH = API_V1 + "/auth";
    public static final String REGISTER = "/register";
    public static final String LOGIN = "/login";
    public static final String REFRESH = "/token/refresh";
    public static final String LOGOUT = "/logout";
    public static final String ME = "/me";

    /** The public keys other services use to check our tokens (standard location). */
    public static final String JWKS = "/.well-known/jwks.json";
}
