package nl.sol.vampiredatabase.person.model;

import java.util.UUID;
import nl.sol.vampiredatabase.common.versioning.VersionedWriteRequest;

public record PersonWriteRequest(UUID indexDataSecurityId, boolean privacyInd)
    implements VersionedWriteRequest {}
