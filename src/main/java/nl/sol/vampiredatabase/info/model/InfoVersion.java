package nl.sol.vampiredatabase.info.model;

import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.Edit;
import nl.sol.vampiredatabase.common.versioning.VersionedEntity;

public record InfoVersion(
    UUID id,
    UUID entityId,
    Edit lastEdit,
    Optional<Edit> nextEdit,
    boolean isFirst,
    UUID indexId,
    String value,
    UUID personId,
    UUID indexDataSecurityId,
    boolean privacyInd,
    boolean statusCurrentInd,
    boolean currentInd)
    implements VersionedEntity {}
