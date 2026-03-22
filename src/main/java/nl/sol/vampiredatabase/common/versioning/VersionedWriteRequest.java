package nl.sol.vampiredatabase.common.versioning;

import java.util.UUID;

public interface VersionedWriteRequest {
  UUID indexDataSecurityId();

  boolean privacyInd();
}
