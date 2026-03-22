package nl.sol.vampiredatabase.info.model;

import java.util.UUID;
import nl.sol.vampiredatabase.common.versioning.VersionedWriteRequest;

public record InfoWriteRequest(
    UUID indexId, String value, UUID personId, UUID indexDataSecurityId, boolean privacyInd)
    implements VersionedWriteRequest {}
