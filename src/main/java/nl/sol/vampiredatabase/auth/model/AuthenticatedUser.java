package nl.sol.vampiredatabase.auth.model;

import java.util.Set;
import java.util.UUID;

public record AuthenticatedUser(
    UUID id,
    String username,
    String displayName,
    String languageId,
    UUID personEntityId,
    boolean active,
    Set<String> permissions) {

  public AuthenticatedUser(
      UUID id,
      String username,
      String displayName,
      String languageId,
      Set<String> permissions) {
    this(id, username, displayName, languageId, null, true, permissions);
  }
}
