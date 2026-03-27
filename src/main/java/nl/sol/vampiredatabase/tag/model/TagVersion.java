package nl.sol.vampiredatabase.tag.model;

import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.Edit;
import nl.sol.vampiredatabase.common.versioning.VersionedEntity;

public record TagVersion(
    UUID id,
    UUID entityId,
    Edit lastEdit,
    Optional<Edit> nextEdit,
    boolean isFirst,
    UUID indexId,
    UUID personId,
    UUID relatedTagId,
    UUID relatedIndexTagId,
    UUID indexDataSecurityId,
    boolean privacyInd,
    boolean statusCurrentInd,
    boolean currentInd)
    implements VersionedEntity {}
