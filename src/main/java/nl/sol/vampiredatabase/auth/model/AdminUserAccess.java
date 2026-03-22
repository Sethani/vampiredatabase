package nl.sol.vampiredatabase.auth.model;

import java.util.Set;
import java.util.UUID;

public record AdminUserAccess(
    UserProfile user, Set<String> permissions, Set<UUID> dataSecurityIds) {}
