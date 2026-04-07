package nl.sol.vampiredatabase.common.security;

import jakarta.enterprise.context.ApplicationScoped;
import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.auth.model.AuthenticatedUser;

@ApplicationScoped
public class SecurityTagAccessService {

  public boolean canRead(
      AuthenticatedUser user, UUID indexDataSecurityId, boolean privacyInd, Set<UUID> grantedTags) {
    return canRead(user, null, indexDataSecurityId, privacyInd, grantedTags);
  }

  public boolean canRead(
      AuthenticatedUser user,
      UUID createdByUserId,
      UUID indexDataSecurityId,
      boolean privacyInd,
      Set<UUID> grantedTags) {
    if (privacyInd) {
      return user.id().equals(createdByUserId) || isPrivileged(user);
    }

    if (isPrivileged(user)) {
      return true;
    }

    return indexDataSecurityId == null || grantedTags.contains(indexDataSecurityId);
  }

  public boolean canAccess(
      AuthenticatedUser user, UUID indexDataSecurityId, boolean privacyInd, Set<UUID> grantedTags) {
    return canAccess(user, null, indexDataSecurityId, privacyInd, grantedTags);
  }

  public boolean canAccess(
      AuthenticatedUser user,
      UUID createdByUserId,
      UUID indexDataSecurityId,
      boolean privacyInd,
      Set<UUID> grantedTags) {
    if (privacyInd) {
      return user.id().equals(createdByUserId);
    }

    if (isPrivileged(user)) {
      return true;
    }

    return indexDataSecurityId == null || grantedTags.contains(indexDataSecurityId);
  }

  public void requireAccess(
      AuthenticatedUser user, UUID indexDataSecurityId, boolean privacyInd, Set<UUID> grantedTags) {
    requireAccess(user, null, indexDataSecurityId, privacyInd, grantedTags);
  }

  public void requireAccess(
      AuthenticatedUser user,
      UUID createdByUserId,
      UUID indexDataSecurityId,
      boolean privacyInd,
      Set<UUID> grantedTags) {
    if (!canAccess(user, createdByUserId, indexDataSecurityId, privacyInd, grantedTags)) {
      throw new SecurityException("User cannot access entity");
    }
  }

  private boolean isPrivileged(AuthenticatedUser user) {
    return hasAnyPermission(user, "Owner");
  }

  public boolean hasAnyPermission(AuthenticatedUser user, String... permissionNames) {
    for (String permissionName : permissionNames) {
      if (user.permissions().contains(permissionName)) {
        return true;
      }
    }
    return false;
  }
}
