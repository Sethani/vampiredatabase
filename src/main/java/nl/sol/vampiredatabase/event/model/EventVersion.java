package nl.sol.vampiredatabase.event.model;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.Edit;
import nl.sol.vampiredatabase.common.versioning.VersionedEntity;

public record EventVersion(
    UUID id,
    UUID entityId,
    Edit lastEdit,
    Optional<Edit> nextEdit,
    boolean isFirst,
    String name,
    String address,
    LocalDate eventDate,
    OffsetDateTime startTime,
    OffsetDateTime endTime,
    UUID domainId,
    UUID hostId,
    String description,
    String urlEn,
    String urlDe,
    String urlNl,
    UUID indexDataSecurityId,
    boolean privacyInd,
    boolean currentInd)
    implements VersionedEntity {}
