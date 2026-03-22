package nl.sol.vampiredatabase.event.model;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import nl.sol.vampiredatabase.common.versioning.VersionedWriteRequest;

public record EventWriteRequest(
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
    boolean privacyInd)
    implements VersionedWriteRequest {}
