package nl.sol.vampiredatabase.common.versioning;

import java.util.UUID;

public interface VersionedEntity extends EditedEntity {
  UUID id();

  UUID entityId();

  UUID indexDataSecurityId();

  boolean privacyInd();
}
