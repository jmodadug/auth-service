package com.rideapp.auth.controller;

import com.jayway.jsonpath.JsonPath;
import com.rideapp.auth.config.RequestLoggingFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The whole login flow against a real Postgres (see application.yml / CI). */
@SpringBootTest(properties = "app.auth.signing.generate-if-missing=true")
class AuthFlowTest {

    private static final String PASSWORD = "correct-horse-1";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private RequestLoggingFilter requestLoggingFilter;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(requestLoggingFilter)
                .apply(springSecurity())
                .build();
    }

    @Test
    void registerLoginRefreshLogout() throws Exception {
        String email = uniqueEmail();

        MvcResult registered = mvc.perform(post("/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email.toUpperCase() + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.roles[0]").value("RIDER"))
                .andExpect(jsonPath("$.accessToken").isString())
                .andExpect(jsonPath("$.refreshToken").isString())
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andReturn();
        String userId = JsonPath.read(registered.getResponse().getContentAsString(), "$.userId");

        // the same email again (any case) is refused
        mvc.perform(post("/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isConflict());

        // wrong password and unknown login give the same answer
        mvc.perform(post("/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + email + "\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Wrong email, mobile number or password"));
        mvc.perform(post("/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"nobody-" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Wrong email, mobile number or password"));

        MvcResult login = mvc.perform(post("/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(userId))
                .andReturn();
        String access = JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");
        String refresh = JsonPath.read(login.getResponse().getContentAsString(), "$.refreshToken");

        // the access token works; no token or a bad one doesn't
        mvc.perform(get("/v1/auth/me").header("Authorization", "Bearer " + access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(userId))
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.phone").doesNotExist());
        mvc.perform(get("/v1/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/auth/me").header("Authorization", "Bearer " + access + "x"))
                .andExpect(status().isUnauthorized());

        // refresh gives new tokens; the old refresh token then counts as stolen and ends the login
        MvcResult refreshed = mvc.perform(post("/v1/auth/token/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String newRefresh = JsonPath.read(refreshed.getResponse().getContentAsString(), "$.refreshToken");
        assertThat(newRefresh).isNotEqualTo(refresh);

        mvc.perform(post("/v1/auth/token/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/v1/auth/token/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + newRefresh + "\"}"))
                .andExpect(status().isUnauthorized());

        // logout ends a login, and doing it twice is fine
        String registeredRefresh = JsonPath.read(registered.getResponse().getContentAsString(), "$.refreshToken");
        mvc.perform(post("/v1/auth/logout").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + registeredRefresh + "\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/v1/auth/logout").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + registeredRefresh + "\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/v1/auth/token/refresh").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + registeredRefresh + "\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void registerAndLoginWithMobileNumber() throws Exception {
        String phone = uniquePhone();
        mvc.perform(post("/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"" + phone + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isCreated());
        // any common way of writing the number works
        mvc.perform(post("/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"+1 " + phone + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void registerChecksTheInput() throws Exception {
        mvc.perform(post("/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + uniqueEmail() + "\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void tooManyWrongPasswordsLockTheLogin() throws Exception {
        String email = uniqueEmail();
        mvc.perform(post("/v1/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isCreated());
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"identifier\":\"" + email + "\",\"password\":\"wrong-password\"}"))
                    .andExpect(status().isUnauthorized());
        }
        // locked now, even with the right password
        mvc.perform(post("/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void publishesOnlyThePublicKey() throws Exception {
        mvc.perform(get("/.well-known/jwks.json"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.keys[0].kty").value("RSA"))
                .andExpect(jsonPath("$.keys[0].alg").value("RS256"))
                .andExpect(jsonPath("$.keys[0].n").isString())
                .andExpect(jsonPath("$.keys[0].d").doesNotExist());
    }

    @Test
    void allowsTheWebAppOrigin() throws Exception {
        mvc.perform(options("/v1/auth/login")
                        .header("Origin", "http://localhost:8090")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "Content-Type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:8090"));
        mvc.perform(options("/v1/auth/login")
                        .header("Origin", "https://evil.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden());
    }

    private static String uniqueEmail() {
        return "rider-" + UUID.randomUUID() + "@example.com";
    }

    /** A random valid US number (area code and exchange start with 2-9). */
    private static String uniquePhone() {
        long n = Math.abs(UUID.randomUUID().getMostSignificantBits() % 10_000_000L);
        return "479" + (2 + n % 8) + String.format("%06d", n % 1_000_000L);
    }
}
