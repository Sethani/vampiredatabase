package nl.sol.vampiredatabase.auth.model;

import java.util.Set;
import java.util.UUID;

public record AuthenticatedUser(
    UUID id,
    String username,
    String displayName,
    int clearanceLevel,
    Set<String> roles,
    Set<String> permissions
) {
}
