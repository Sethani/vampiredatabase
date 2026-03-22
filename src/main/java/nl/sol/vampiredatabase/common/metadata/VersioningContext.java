package nl.sol.vampiredatabase.common.metadata;

import java.time.OffsetDateTime;
import java.util.UUID;

public record VersioningContext(
    UUID historyGroupId,
    UUID rollbackGroupId,
    UUID changeSetId,
    OffsetDateTime occurredAt,
    UUID actorUserId,
    String ownerType,
    UUID ownerEntityId) {}
