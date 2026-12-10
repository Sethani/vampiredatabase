package nl.sol.vampiredatabase.common.versioning;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.jooq.DSLContext;

public interface VersionedAggregateRepository<
    T extends VersionedEntity, W extends VersionedWriteRequest> {

  Optional<T> findCurrentByEntityId(DSLContext dsl, UUID entityId, UUID callerUserId);

  Optional<T> findByEntityIdAt(
      DSLContext dsl, UUID entityId, OffsetDateTime timestamp, UUID callerUserId);

  List<T> findVersionsBetween(
      DSLContext dsl, UUID entityId, OffsetDateTime from, OffsetDateTime until, UUID callerUserId);

  UUID insertVersion(DSLContext dsl, UUID entityId, W request);

  boolean markNotCurrent(DSLContext dsl, UUID versionId);

  Set<UUID> findGrantedSecurityTags(DSLContext dsl, UUID userId);
}
