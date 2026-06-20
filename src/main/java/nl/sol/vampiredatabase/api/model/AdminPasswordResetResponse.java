package nl.sol.vampiredatabase.api.model;

import nl.sol.vampiredatabase.generated.model.UserResponse;

public record AdminPasswordResetResponse(
    String temporaryPassword, UserResponse user, int revokedRefreshTokenCount) {}
