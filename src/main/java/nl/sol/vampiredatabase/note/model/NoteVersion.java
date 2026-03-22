package nl.sol.vampiredatabase.note.model;

import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.Edit;
import nl.sol.vampiredatabase.common.versioning.VersionedEntity;

public record NoteVersion(
    UUID id,
    UUID entityId,
    Edit lastEdit,
    Optional<Edit> nextEdit,
    boolean isFirst,
    String itemType,
    UUID itemId,
    String value,
    UUID indexDataSecurityId,
    boolean privacyInd,
    boolean currentInd)
    implements VersionedEntity {}
