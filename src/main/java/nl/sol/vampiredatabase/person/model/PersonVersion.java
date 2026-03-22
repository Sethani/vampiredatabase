package nl.sol.vampiredatabase.person.model;

import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.Edit;
import nl.sol.vampiredatabase.common.versioning.VersionedEntity;

public record PersonVersion(
    UUID id,
    UUID entityId,
    Edit lastEdit,
    Optional<Edit> nextEdit,
    boolean isFirst,
    UUID indexDataSecurityId,
    boolean privacyInd,
    boolean currentInd)
    implements VersionedEntity {}
