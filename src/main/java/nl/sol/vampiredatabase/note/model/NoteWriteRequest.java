package nl.sol.vampiredatabase.note.model;

import java.util.UUID;
import nl.sol.vampiredatabase.common.versioning.VersionedWriteRequest;

public record NoteWriteRequest(
    String itemType, UUID itemId, String value, UUID indexDataSecurityId, boolean privacyInd)
    implements VersionedWriteRequest {}
