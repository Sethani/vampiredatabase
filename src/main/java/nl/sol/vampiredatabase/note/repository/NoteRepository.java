package nl.sol.vampiredatabase.note.repository;

import static nl.sol.vampiredatabase.jooq.Tables.METADATA;
import static nl.sol.vampiredatabase.jooq.Tables.NOTE;

import jakarta.enterprise.context.ApplicationScoped;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import nl.sol.vampiredatabase.common.metadata.VersionedMetadataQuery;
import nl.sol.vampiredatabase.common.versioning.AbstractSecuredVersionedTableRepository;
import nl.sol.vampiredatabase.common.versioning.VersionedInsertSpec;
import nl.sol.vampiredatabase.note.model.NoteVersion;
import nl.sol.vampiredatabase.note.model.NoteWriteRequest;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.impl.SQLDataType;

@ApplicationScoped
public class NoteRepository extends AbstractSecuredVersionedTableRepository<NoteVersion, NoteWriteRequest> {

  private static final Field<UUID> ENTITY_ID_FIELD = uuidField("note", "entity_id");
  private static final Field<UUID> INDEX_DATA_SECURITY_ID_FIELD =
      uuidField("note", "index_data_security_id");
  private static final Field<Boolean> PRIVACY_IND_FIELD = booleanField("note", "privacy_ind");
  private static final Field<Boolean> CURRENT_IND_FIELD = booleanField("note", "current_ind");
  private static final Field<String> ITEM_TYPE_FIELD =
      org.jooq.impl.DSL.field(org.jooq.impl.DSL.name("note", "item_type"), SQLDataType.CLOB);
  private static final Field<UUID> ITEM_ID_FIELD = uuidField("note", "item_id");
  private static final Field<String> VALUE_FIELD =
      org.jooq.impl.DSL.field(org.jooq.impl.DSL.name("note", "value"), SQLDataType.CLOB);

  public NoteRepository(VersionedMetadataQuery versionedMetadataQuery) {
    super(
        versionedMetadataQuery,
        "note",
        NOTE,
        NOTE.ID,
        ENTITY_ID_FIELD,
        CURRENT_IND_FIELD,
        PRIVACY_IND_FIELD);
  }

  @Override
  protected VersionedInsertSpec insertSpec(UUID versionId, UUID entityId, NoteWriteRequest request) {
    return new VersionedInsertSpec(
        NOTE,
        new Field<?>[] {
          NOTE.ID,
          uuidField("entity_id"),
          NOTE.ITEM_TYPE,
          NOTE.ITEM_ID,
          NOTE.VALUE,
          INDEX_DATA_SECURITY_ID_FIELD,
          PRIVACY_IND_FIELD,
          CURRENT_IND_FIELD
        },
        new Object[] {
          versionId,
          entityId,
          request.itemType(),
          request.itemId(),
          request.value(),
          request.indexDataSecurityId(),
          request.privacyInd(),
          true
        });
  }

  @Override
  protected Field<?>[] selectFields() {
    return versionedSelectFields(
        NOTE.ID,
        ENTITY_ID_FIELD,
        ITEM_TYPE_FIELD,
        ITEM_ID_FIELD,
        VALUE_FIELD,
        INDEX_DATA_SECURITY_ID_FIELD,
        PRIVACY_IND_FIELD,
        CURRENT_IND_FIELD);
  }

  @Override
  protected NoteVersion mapRecord(Record record) {
    return new NoteVersion(
        record.get(NOTE.ID),
        record.get(ENTITY_ID_FIELD),
        lastEdit(record),
        nextEdit(record),
        isFirst(record),
        record.get(ITEM_TYPE_FIELD),
        record.get(ITEM_ID_FIELD),
        record.get(VALUE_FIELD),
        record.get(INDEX_DATA_SECURITY_ID_FIELD),
        Boolean.TRUE.equals(record.get(PRIVACY_IND_FIELD)),
        Boolean.TRUE.equals(record.get(CURRENT_IND_FIELD)));
  }

  public List<NoteVersion> findCurrentByTarget(
      org.jooq.DSLContext dsl, String itemType, UUID itemId, UUID callerUserId) {
    return dsl.select(selectFields())
        .from(NOTE)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("note"))
        .and(METADATA.ITEM_ID.eq(NOTE.ID))
        .and(METADATA.SEEN_UNTIL.eq(openEnded()))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(ITEM_TYPE_FIELD.eq(itemType))
        .and(ITEM_ID_FIELD.eq(itemId))
        .and(CURRENT_IND_FIELD.eq(true))
        .and(PRIVACY_IND_FIELD.eq(false).or(METADATA.CREATED_BY.eq(callerUserId)))
        .orderBy(METADATA.SEEN_FROM.asc(), NOTE.ID.asc())
        .fetch(this::mapRecord);
  }

  public List<NoteVersion> findByTargetAt(
      org.jooq.DSLContext dsl,
      String itemType,
      UUID itemId,
      OffsetDateTime timestamp,
      UUID callerUserId) {
    return dsl.select(selectFields())
        .from(NOTE)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("note"))
        .and(METADATA.ITEM_ID.eq(NOTE.ID))
        .and(METADATA.SEEN_FROM.le(timestamp))
        .and(METADATA.SEEN_UNTIL.gt(timestamp))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(ITEM_TYPE_FIELD.eq(itemType))
        .and(ITEM_ID_FIELD.eq(itemId))
        .and(PRIVACY_IND_FIELD.eq(false).or(METADATA.CREATED_BY.eq(callerUserId)))
        .orderBy(METADATA.SEEN_FROM.asc(), NOTE.ID.asc())
        .fetch(this::mapRecord);
  }

  public List<NoteVersion> findAllByTarget(
      org.jooq.DSLContext dsl, String itemType, UUID itemId, UUID callerUserId) {
    return dsl.select(selectFields())
        .from(NOTE)
        .join(METADATA)
        .on(METADATA.ITEM_TYPE.eq("note"))
        .and(METADATA.ITEM_ID.eq(NOTE.ID))
        .leftJoin(lastEditUser())
        .on(lastEditUserIdField().eq(METADATA.CREATED_BY))
        .leftJoin(nextEditUser())
        .on(nextEditUserIdField().eq(METADATA.DELETED_BY))
        .where(ITEM_TYPE_FIELD.eq(itemType))
        .and(ITEM_ID_FIELD.eq(itemId))
        .and(PRIVACY_IND_FIELD.eq(false).or(METADATA.CREATED_BY.eq(callerUserId)))
        .orderBy(METADATA.SEEN_FROM.asc(), NOTE.ID.asc())
        .fetch(this::mapRecord);
  }
}
