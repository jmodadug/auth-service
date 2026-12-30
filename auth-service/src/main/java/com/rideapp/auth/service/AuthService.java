package com.rideapp.auth.service;

import com.rideapp.auth.config.AuthProperties;
import com.rideapp.auth.entity.Credential;
import com.rideapp.auth.entity.CredentialStatus;
import com.rideapp.auth.entity.RefreshToken;
import com.rideapp.auth.enums.Role;
import com.rideapp.auth.exception.ApiException;
import com.rideapp.auth.mapper.ResponseMapper;
import com.rideapp.auth.model.LoginRequest;
import com.rideapp.auth.model.MeResponse;
import com.rideapp.auth.model.RegisterRequest;
import com.rideapp.auth.model.TokenResponse;
import com.rideapp.auth.repository.CredentialRepository;
import com.rideapp.auth.repository.RefreshTokenRepository;
import com.rideapp.auth.security.AccessTokenIssuer;
import com.rideapp.auth.util.PhoneNumbers;
import com.rideapp.auth.util.TokenHashing;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Register, log in with a password, refresh, log out. Passwords are kept only as BCrypt hashes and refresh tokens
 * only as SHA-256 hashes. Logs carry ids only: never emails, phone numbers, passwords or tokens.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    /** The same answer for an unknown login and a wrong password, so nobody can probe which accounts exist. */
    static final String WRONG_LOGIN = "Wrong email, mobile number or password";
    static final String LOGIN_EXPIRED = "Your login has expired. Please log in again.";
    private static final int BCRYPT_MAX_BYTES = 72;

    private final CredentialRepository credentials;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenIssuer accessTokens;
    private final AuthProperties properties;
    private final TransactionTemplate transactionTemplate;
    private final Clock clock;

    /** Compared against when the login doesn't exist, so a wrong login takes as long as a wrong password. */
    private String unknownUserHash;

    public TokenResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        String phone = request.phone() == null || request.phone().isBlank() ? null : PhoneNumbers.normalizeUs(request.phone());
        if (email == null && phone == null) {
            throw ApiException.badRequest("Enter an email or a mobile number");
        }
        checkPasswordRules(request.password());
        if ((email != null && credentials.existsByEmail(email)) || (phone != null && credentials.existsByPhone(phone))) {
            throw ApiException.conflict("An account with this email or mobile number already exists. Log in instead.");
        }
        Credential credential = Credential.builder()
                .userId(UUID.randomUUID())
                .email(email)
                .phone(phone)
                .passwordHash(passwordEncoder.encode(request.password()))
                .roles(new HashSet<>(Set.of(Role.RIDER)))
                .build();
        String refreshValue = TokenHashing.newToken();
        Credential saved = transactionTemplate.execute(status -> {
            Credential created = credentials.save(credential);
            refreshTokens.save(newRefreshToken(created.getUserId(), UUID.randomUUID(), refreshValue));
            return created;
        });
        log.info("Registered user {}", saved.getUserId());
        return tokens(saved, refreshValue);
    }

    public TokenResponse login(LoginRequest request) {
        Instant now = Instant.now(clock);
        Optional<Credential> found = findByIdentifier(request.identifier());
        if (found.isEmpty()) {
            passwordEncoder.matches(request.password(), unknownUserHash());
            log.info("Login refused: unknown login");
            throw ApiException.unauthorized(WRONG_LOGIN);
        }
        Credential credential = found.get();
        if (credential.isLocked(now)) {
            log.info("Login refused: user {} is locked", credential.getUserId());
            throw ApiException.tooManyRequests("Too many wrong passwords. Try again in a few minutes or reset your password.");
        }
        if (!passwordEncoder.matches(request.password(), credential.getPasswordHash())) {
            recordWrongPassword(credential, now);
            throw ApiException.unauthorized(WRONG_LOGIN);
        }
        if (credential.getStatus() != CredentialStatus.ACTIVE) {
            log.info("Login refused: user {} is disabled", credential.getUserId());
            throw ApiException.forbidden("This account is turned off. Contact support.");
        }
        credential.setFailedLoginCount(0);
        credential.setLockedUntil(null);
        credential.setLastLoginAt(now);
        String refreshValue = TokenHashing.newToken();
        Credential saved = transactionTemplate.execute(status -> {
            Credential updated = credentials.save(credential);
            refreshTokens.save(newRefreshToken(updated.getUserId(), UUID.randomUUID(), refreshValue));
            return updated;
        });
        log.info("User {} logged in", saved.getUserId());
        return tokens(saved, refreshValue);
    }

    /**
     * Trades a refresh token for new tokens. The old one stops working. If a token that was already traded comes
     * back, it was copied: that whole login (family) is ended and the user has to log in again.
     */
    public TokenResponse refresh(String refreshValue) {
        Instant now = Instant.now(clock);
        RefreshToken current = refreshTokens.findByTokenHash(TokenHashing.sha256(refreshValue))
                .orElseThrow(() -> ApiException.unauthorized(LOGIN_EXPIRED));
        if (current.isRevoked()) {
            transactionTemplate.executeWithoutResult(status -> refreshTokens.revokeFamily(current.getFamilyId(), now));
            log.warn("Reused refresh token {} for user {}: ended login family {}",
                    current.getId(), current.getUserId(), current.getFamilyId());
            throw ApiException.unauthorized(LOGIN_EXPIRED);
        }
        if (current.isExpired(now)) {
            throw ApiException.unauthorized(LOGIN_EXPIRED);
        }
        Credential credential = credentials.findById(current.getUserId())
                .filter(c -> c.getStatus() == CredentialStatus.ACTIVE)
                .orElseThrow(() -> ApiException.unauthorized(LOGIN_EXPIRED));

        String nextValue = TokenHashing.newToken();
        RefreshToken next = newRefreshToken(credential.getUserId(), current.getFamilyId(), nextValue);
        current.setRevokedAt(now);
        current.setReplacedBy(next.getId());
        transactionTemplate.executeWithoutResult(status -> {
            refreshTokens.save(current);   // a second refresh racing this one fails here (409, optimistic lock)
            refreshTokens.save(next);
        });
        log.info("Refreshed tokens for user {} (refresh token {} replaced by {})",
                credential.getUserId(), current.getId(), next.getId());
        return tokens(credential, nextValue);
    }

    /** Ends this login. Unknown or already-ended tokens are fine: logging out twice is not an error. */
    public void logout(String refreshValue) {
        Instant now = Instant.now(clock);
        refreshTokens.findByTokenHash(TokenHashing.sha256(refreshValue)).ifPresent(token -> {
            transactionTemplate.executeWithoutResult(status -> refreshTokens.revokeFamily(token.getFamilyId(), now));
            log.info("User {} logged out (login family {})", token.getUserId(), token.getFamilyId());
        });
    }

    public MeResponse me(UUID userId) {
        return credentials.findById(userId)
                .map(ResponseMapper::toMeResponse)
                .orElseThrow(() -> ApiException.notFound("User"));
    }

    private void recordWrongPassword(Credential credential, Instant now) {
        int failures = credential.getFailedLoginCount() + 1;
        if (failures >= properties.password().maxFailedLogins()) {
            credential.setFailedLoginCount(0);
            credential.setLockedUntil(now.plus(properties.password().lockDuration()));
            log.info("Login refused: wrong password for user {}, locked", credential.getUserId());
        } else {
            credential.setFailedLoginCount(failures);
            log.info("Login refused: wrong password for user {} ({} in a row)", credential.getUserId(), failures);
        }
        credentials.save(credential);
    }

    private Optional<Credential> findByIdentifier(String identifier) {
        String value = identifier.trim();
        if (value.contains("@")) {
            return credentials.findByEmail(normalizeEmail(value));
        }
        try {
            return credentials.findByPhone(PhoneNumbers.normalizeUs(value));
        } catch (ApiException notAPhoneNumber) {
            return Optional.empty();
        }
    }

    private void checkPasswordRules(String password) {
        if (password.length() < properties.password().minLength()) {
            throw ApiException.badRequest("Use at least " + properties.password().minLength() + " characters for your password");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > BCRYPT_MAX_BYTES) {
            throw ApiException.badRequest("That password is too long");
        }
    }

    private RefreshToken newRefreshToken(UUID userId, UUID familyId, String value) {
        Instant now = Instant.now(clock);
        return RefreshToken.builder()
                .id(UUID.randomUUID())
                .userId(userId)
                .familyId(familyId)
                .tokenHash(TokenHashing.sha256(value))
                .createdAt(now)
                .expiresAt(now.plus(properties.refreshTokenTtl()))
                .build();
    }

    private TokenResponse tokens(Credential credential, String refreshValue) {
        String access = accessTokens.issue(credential.getUserId(), credential.getRoles());
        return ResponseMapper.toTokenResponse(credential, access, properties.accessTokenTtl(),
                refreshValue, properties.refreshTokenTtl());
    }

    private String unknownUserHash() {
        if (unknownUserHash == null) {
            unknownUserHash = passwordEncoder.encode(TokenHashing.newToken());
        }
        return unknownUserHash;
    }

    private static String normalizeEmail(String email) {
        return email == null || email.isBlank() ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
