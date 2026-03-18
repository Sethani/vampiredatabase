package nl.sol.vampiredatabase.auth.model;

import java.util.UUID;

public record UserAccount(
    UUID id,
    String username,
    String displayName,
    String passwordHash,
    int clearanceLevel,
    boolean active
) {
}
