package nl.sol.vampiredatabase.common.versioning;

import static nl.sol.vampiredatabase.jooq.Tables.USER_DATA_SECURITY;

import java.util.Set;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.VersionedMetadataQuery;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Table;

public abstract class AbstractSecuredVersionedTableRepository<
        T extends VersionedEntity, W extends VersionedWriteRequest>
    extends AbstractVersionedTableRepository<T, W> {

  protected AbstractSecuredVersionedTableRepository() {}

  protected AbstractSecuredVersionedTableRepository(
      VersionedMetadataQuery versionedMetadataQuery,
      String itemType,
      Table<?> table,
      Field<UUID> versionIdField,
      Field<UUID> entityIdField,
      Field<Boolean> currentIndField,
      Field<Boolean> privacyIndField) {
    super(
        versionedMetadataQuery,
        itemType,
        table,
        versionIdField,
        entityIdField,
        currentIndField,
        privacyIndField);
  }

  @Override
  public Set<UUID> findGrantedSecurityTags(DSLContext dsl, UUID userId) {
    return Set.copyOf(
        dsl.select(USER_DATA_SECURITY.INDEX_DATA_SECURITY_ID)
            .from(USER_DATA_SECURITY)
            .where(USER_DATA_SECURITY.USER_ID.eq(userId))
            .fetch(USER_DATA_SECURITY.INDEX_DATA_SECURITY_ID));
  }
}
