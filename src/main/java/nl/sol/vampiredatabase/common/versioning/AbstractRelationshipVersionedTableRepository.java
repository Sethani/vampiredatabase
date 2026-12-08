package nl.sol.vampiredatabase.common.versioning;

import static org.jooq.impl.DSL.table;

import java.util.NoSuchElementException;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.VersionedMetadataQuery;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Table;

public abstract class AbstractRelationshipVersionedTableRepository<
        T extends VersionedEntity, W extends VersionedWriteRequest>
    extends AbstractVersionedTableRepository<T, W> {

  protected AbstractRelationshipVersionedTableRepository() {}

  protected AbstractRelationshipVersionedTableRepository(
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

  protected final UUID resolveCurrentVersionId(DSLContext dsl, String tableName, UUID entityId) {
    Field<UUID> entityIdField = uuidField(tableName, "entity_id");
    Field<Boolean> currentIndField = booleanField(tableName, "current_ind");
    Field<UUID> idField = uuidField(tableName, "id");

    UUID versionId =
        dsl.select(idField)
            .from(table(tableName))
            .where(entityIdField.eq(entityId))
            .and(currentIndField.eq(true))
            .fetchOne(idField);

    if (versionId == null) {
      throw new NoSuchElementException("Referenced entity is not current: " + tableName);
    }

    return versionId;
  }
}
