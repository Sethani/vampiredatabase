package nl.sol.vampiredatabase.boon.model;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.Edit;
import nl.sol.vampiredatabase.common.versioning.VersionedEntity;

public record Boon(
    UUID id,
    UUID entityId,
    Edit lastEdit,
    Optional<Edit> nextEdit,
    boolean isFirst,
    UUID debtorId,
    UUID creditorId,
    UUID indexId,
    OffsetDateTime grantedAt,
    OffsetDateTime fulfilledAt,
    UUID createdByUserId,
    UUID indexDataSecurityId,
    boolean privacyInd,
    boolean currentInd)
    implements VersionedEntity {}
