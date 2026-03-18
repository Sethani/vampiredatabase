package nl.sol.vampiredatabase.auth.service;

import io.smallrye.jwt.build.Jwt;
import jakarta.enterprise.context.ApplicationScoped;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;

@ApplicationScoped
public class TokenService {

    private final AuthConfig authConfig;
    private final SecureRandom secureRandom = new SecureRandom();

    public TokenService(AuthConfig authConfig) {
        this.authConfig = authConfig;
    }

    public String createAccessToken(AuthenticatedUser user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(authConfig.accessTokenTtl());

        return Jwt.issuer(authConfig.issuer())
            .subject(user.id().toString())
            .upn(user.username())
            .preferredUserName(user.username())
            .groups(user.roles())
            .claim("clearance_level", user.clearanceLevel())
            .claim("permissions", user.permissions())
            .issuedAt(now)
            .expiresAt(expiresAt)
            .sign();
    }

    public long accessTokenExpiresInSeconds() {
        return authConfig.accessTokenTtl().toSeconds();
    }

    public RawRefreshToken issueRefreshToken(UUID userId) {
        UUID tokenId = UUID.randomUUID();
        String rawToken = randomUrlSafeToken();
        String encoded = tokenId + "." + rawToken;
        String tokenHash = hash(encoded);
        OffsetDateTime expiresAt = OffsetDateTime.now(ZoneOffset.UTC).plus(authConfig.refreshTokenTtl());
        return new RawRefreshToken(tokenId, userId, encoded, tokenHash, expiresAt);
    }

    public String hashRefreshToken(String rawToken) {
        return hash(rawToken);
    }

    private String randomUrlSafeToken() {
        byte[] bytes = new byte[48];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String value) {
        try {
            MessageDigest messageDigest = MessageDigest.getInstance("SHA-256");
            byte[] digest = messageDigest.digest(value.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 must be available", exception);
        }
    }

    public record RawRefreshToken(
        UUID tokenId,
        UUID userId,
        String rawToken,
        String tokenHash,
        OffsetDateTime expiresAt
    ) {
    }
}
