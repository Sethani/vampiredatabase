package nl.sol.vampiredatabase.auth.model;

import java.time.OffsetDateTime;
import java.util.UUID;

public record RefreshTokenRecord(
    UUID id,
    UUID userId,
    String tokenHash,
    OffsetDateTime expiresAt,
    OffsetDateTime revokedAt
) {
}
